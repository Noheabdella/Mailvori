package com.mailvori.android

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import com.mailvori.model.*
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activity-scoped disposable account. No credential persistence or process-death recovery. */
internal class LiveMailState(
    private val operations: CoroutineScope,
    private val io: CoroutineDispatcher
) : ViewModel() {
    constructor() : this(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), Dispatchers.IO)
    var isOpen by mutableStateOf(false)
        private set
    var accountId = UUID.randomUUID().toString()
        private set
    var address by mutableStateOf("")
    var username by mutableStateOf("")
    var incomingHost by mutableStateOf("")
    var incomingPort by mutableStateOf("993")
    var incomingUpgrade by mutableStateOf(false)
    var outgoingHost by mutableStateOf("")
    var outgoingPort by mutableStateOf("465")
    var outgoingUpgrade by mutableStateOf(false)
    var connection by mutableStateOf<MailConnection?>(null)
    var headers by mutableStateOf<List<InboxHeader>>(emptyList())
    var selected by mutableStateOf<InboxHeader?>(null)
    var reader by mutableStateOf<String?>(null)
    var recipient by mutableStateOf("")
    var subject by mutableStateOf("")
    var body by mutableStateOf("")
    var composing by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var status by mutableStateOf("")
    var uncertain by mutableStateOf(false)

    fun open() { isOpen = true }
    fun close() {
        if (busy) return
        isOpen = false
        // Keep an unresolved delivery visible if the experiment is reopened.
        if (uncertain) return
        accountId = UUID.randomUUID().toString()
        address = ""; username = ""; incomingHost = ""; incomingPort = "993"
        incomingUpgrade = false; outgoingHost = ""; outgoingPort = "465"; outgoingUpgrade = false
        connection = null; headers = emptyList(); selected = null; reader = null
        recipient = ""; subject = ""; body = ""; composing = false; status = ""
    }

    fun configure(): MailConnection = MailConnection(
        accountId, address.trim(), username.ifBlank { address.trim() }.trim(),
        MailEndpoint(incomingHost.trim(), incomingPort.toInt(),
            if (incomingUpgrade) MailTlsMode.StartTls else MailTlsMode.Implicit),
        MailEndpoint(outgoingHost.trim(), outgoingPort.toInt(),
            if (outgoingUpgrade) MailTlsMode.StartTls else MailTlsMode.Implicit)
    )

    // Main-thread entry points; no references to the Activity or composition.
    // Password is consumed by the UI and retained only by the in-flight call.
    internal fun <T> perform(password: String, submission: Boolean = false, action: (String) -> T, success: (T) -> Unit) {
        if (busy || password.isEmpty() || (submission && uncertain)) return
        busy = true
        status = "Operation in progress"
        operations.launch {
            try {
                val result = withContext(io) { action(password) }
                success(result)
            } catch (cancelled: CancellationException) {
                if (submission) markUncertain()
                throw cancelled
            } catch (_: Exception) {
                if (submission) markUncertain()
                else status = "Operation failed. Verify credentials, server settings and TLS. No automatic retry."
            } finally {
                busy = false
            }
        }
    }

    private fun markUncertain() {
        uncertain = true
        status = "Submission uncertain. Do not resend automatically."
    }

    fun refresh(config: MailConnection, password: String) {
        perform(password, action = { TlsMailTransport(config).listInbox(it) }) { items ->
            connection = config; headers = items; selected = null; reader = null
            status = "Inbox refreshed: ${items.size} recent messages"
        }
    }
    fun read(config: MailConnection, header: InboxHeader, password: String) {
        check(header.accountId == config.accountId)
        perform(password, action = { TlsMailTransport(config).readPlainText(it, header.uidValidity, header.uid) }) {
            reader = it; status = "Plain-text message loaded"
        }
    }
    fun submit(config: MailConnection, password: String) {
        val to = recipient; val title = subject; val message = body
        perform(password, submission = true, action = { TlsMailTransport(config).sendPlainText(it, to, title, message) }, success = ::recordSubmission)
    }
    internal fun recordSubmission(result: DeliveryOutcome) {
        when (result) {
            DeliveryOutcome.Accepted -> {
                status = "SMTP server accepted the message. Final delivery is not confirmed."
                recipient = ""; subject = ""; body = ""; composing = false
            }
            DeliveryOutcome.NotSubmitted -> status = "Connection or authentication failed before submission."
            DeliveryOutcome.Uncertain -> markUncertain()
        }
    }
    override fun onCleared() {
        operations.cancel()
        super.onCleared()
    }
}
