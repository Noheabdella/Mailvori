package com.mailvori.model

import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message as WireMessage
import jakarta.mail.MessagingException
import jakarta.mail.Session
import jakarta.mail.UIDFolder
import jakarta.mail.internet.ContentType
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Date
import java.util.Properties

enum class MailTlsMode { Implicit, StartTls }

data class MailEndpoint(val host: String, val port: Int, val tls: MailTlsMode) {
    init {
        require(host.length in 1..253 && host.matches(Regex("[A-Za-z0-9.-]+")) &&
            host.split('.').all { it.length in 1..63 && it.first().isLetterOrDigit() && it.last().isLetterOrDigit() }) {
            "Use a valid DNS hostname or IPv4 address"
        }
        require(port in 1..65535) { "Invalid port" }
    }
}

/** Configuration never contains passwords or tokens. */
data class MailConnection(
    val accountId: String,
    val address: String,
    val username: String,
    val incoming: MailEndpoint,
    val outgoing: MailEndpoint
) {
    init {
        require(accountId.isNotBlank() && username.isNotBlank() && username.none { it.isISOControl() })
        checkedAddress(address)
    }
}

data class InboxHeader(
    val accountId: String,
    val uidValidity: Long,
    val uid: Long,
    val sender: String,
    val subject: String,
    val receivedAtMillis: Long,
    val unread: Boolean
)

enum class DeliveryOutcome {
    /** Server accepted SMTP DATA; not proof of final recipient delivery. */
    Accepted,
    /** No send was attempted because connection/authentication failed. */
    NotSubmitted,
    /** Submission may have happened. Never automatically retry this result. */
    Uncertain
}

internal fun checkedAddress(value: String): InternetAddress {
    require(value.length in 3..320 && value.none { it.isISOControl() })
    val parsed = InternetAddress(value, true)
    parsed.validate()
    require(!parsed.isGroup && parsed.personal == null && parsed.address == value &&
        '@' in value) { "Enter one bare email address" }
    return parsed
}

internal fun transportProperties(protocol: String, endpoint: MailEndpoint): Properties {
    require(protocol in setOf("imap", "imaps", "smtp", "smtps"))
    require(protocol.endsWith("s") == (endpoint.tls == MailTlsMode.Implicit))
    val p = "mail." + protocol + "."
    return Properties().apply {
        setProperty("mail.debug", "false")
        setProperty(p + "host", endpoint.host)
        setProperty(p + "port", endpoint.port.toString())
        setProperty(p + "ssl.enable", (endpoint.tls == MailTlsMode.Implicit).toString())
        setProperty(p + "ssl.checkserveridentity", "true")
        setProperty(p + "starttls.enable", (endpoint.tls == MailTlsMode.StartTls).toString())
        setProperty(p + "starttls.required", (endpoint.tls == MailTlsMode.StartTls).toString())
        setProperty(p + "ssl.protocols", "TLSv1.3 TLSv1.2")
        setProperty(p + "connectiontimeout", "15000")
        setProperty(p + "timeout", "15000")
        setProperty(p + "writetimeout", "15000")
        setProperty(p + "auth", "true")
        if (protocol.startsWith("imap")) setProperty(p + "peek", "true")
    }
}

/**
 * Blocking real IMAP/SMTP adapter, not yet wired into the Android UI.
 * Caller must use an I/O worker and disposable accounts until integration
 * and security validation are complete. Credentials are supplied per call;
 * no persistence, logging, TLS exceptions or retry policy is provided here.
 */
class TlsMailTransport(private val connection: MailConnection) {
    private fun protocol(base: String, endpoint: MailEndpoint) =
        if (endpoint.tls == MailTlsMode.Implicit) base + "s" else base

    private fun <T> withInbox(secret: String, operation: (Folder, UIDFolder) -> T): T {
        require(secret.isNotEmpty())
        val endpoint = connection.incoming
        val protocol = protocol("imap", endpoint)
        val session = Session.getInstance(transportProperties(protocol, endpoint))
        val store = session.getStore(protocol)
        var folder: Folder? = null
        try {
            store.connect(endpoint.host, endpoint.port, connection.username, secret)
            val inbox = store.getFolder("INBOX")
            folder = inbox
            inbox.open(Folder.READ_ONLY)
            val uids = inbox as? UIDFolder ?: error("Provider does not expose stable IMAP UIDs")
            require(uids.uidValidity > 0) { "Invalid mailbox UID validity" }
            return operation(inbox, uids)
        } finally {
            try { folder?.let { if (it.isOpen) it.close(false) } } catch (_: MessagingException) {}
            try { if (store.isConnected) store.close() } catch (_: MessagingException) {}
        }
    }

    fun listInbox(secret: String, limit: Int = 25): List<InboxHeader> {
        require(limit in 1..100)
        return withInbox(secret) { inbox, uids ->
            val count = inbox.messageCount
            if (count <= 0) emptyList() else
                inbox.getMessages(maxOf(1, count - limit + 1), count).reversed().map { message ->
                    val uid = uids.getUID(message)
                    require(uid > 0) { "Invalid message UID" }
                    InboxHeader(connection.accountId, uids.uidValidity, uid,
                        message.from?.joinToString(", ")?.take(512).orEmpty(),
                        message.subject.orEmpty().take(1024),
                        message.receivedDate?.time ?: message.sentDate?.time ?: 0L,
                        !message.isSet(Flags.Flag.SEEN))
                }
        }
    }

    /** Plain-text single-part preview only; never renders HTML or loads attachments. */
    fun readPlainText(secret: String, uidValidity: Long, uid: Long): String {
        require(uidValidity > 0 && uid > 0)
        return withInbox(secret) { _, uids ->
            require(uidValidity == uids.uidValidity) { "Mailbox identity changed; refresh required" }
            val message = requireNotNull(uids.getMessageByUID(uid)) { "Message not found" }
            require(message.isMimeType("text/plain")) { "Only single-part plain text is supported" }
            val charset = ContentType(message.contentType).getParameter("charset") ?: "US-ASCII"
            message.inputStream.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    require(output.size() + n <= 65536) { "Message exceeds preview limit" }
                    output.write(buffer, 0, n)
                }
                String(output.toByteArray(), Charset.forName(charset))
            }
        }
    }

    fun sendPlainText(secret: String, to: String, subject: String, body: String): DeliveryOutcome {
        require(secret.isNotEmpty())
        require(subject.length <= 998 && subject.none { it.isISOControl() })
        require(body.length <= 65536)
        val recipient = checkedAddress(to)
        val from = checkedAddress(connection.address)
        val endpoint = connection.outgoing
        val protocol = protocol("smtp", endpoint)
        val props = transportProperties(protocol, endpoint)
        props.setProperty("mail." + protocol + ".from", connection.address)
        val session = Session.getInstance(props)
        val message = MimeMessage(session).apply {
            setFrom(from)
            setRecipient(WireMessage.RecipientType.TO, recipient)
            setSubject(subject, "UTF-8")
            setText(body, "UTF-8")
            sentDate = Date()
            saveChanges()
        }
        val transport = session.getTransport(protocol)
        try {
            try {
                transport.connect(endpoint.host, endpoint.port, connection.username, secret)
            } catch (_: MessagingException) {
                return DeliveryOutcome.NotSubmitted
            }
            return try {
                transport.sendMessage(message, message.allRecipients)
                DeliveryOutcome.Accepted
            } catch (_: MessagingException) {
                DeliveryOutcome.Uncertain
            }
        } finally {
            try { if (transport.isConnected) transport.close() } catch (_: MessagingException) {}
        }
    }
}
