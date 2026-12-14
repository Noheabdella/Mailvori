import com.mailvori.model.*
import java.io.BufferedReader
import java.io.BufferedWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.util.Base64
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

// All servers bind exclusively to loopback. No real accounts or remote mail.
private const val USER = "fixture@example.test"
private const val SECRET = "local-fixture-only"
private const val STORE_PASSWORD = "fixture-store-only"

private fun Socket.reader() = getInputStream().bufferedReader(Charsets.US_ASCII)
private fun Socket.writer() = getOutputStream().bufferedWriter(Charsets.US_ASCII)
private fun BufferedWriter.reply(line: String) { write(line); write("\r\n"); flush() }
private fun BufferedReader.command(): String = readLine() ?: error("Client disconnected")
private fun encoded(s: String) = Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))

private fun runKeytool(vararg args: String) {
    val keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString()
    val process = ProcessBuilder(listOf(keytool) + args).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    check(process.waitFor(30, TimeUnit.SECONDS)) { "Fixture keytool timed out" }
    check(process.exitValue() == 0) { "Fixture keytool failed: " + output.take(500) }
}

private fun createTlsFixture(dir: Path): SSLContext {
    val keys = dir.resolve("server.p12").toString()
    val cert = dir.resolve("server.cer").toString()
    val trust = dir.resolve("trust.p12").toString()
    runKeytool("-genkeypair", "-alias", "fixture", "-keyalg", "RSA", "-keysize", "2048",
        "-validity", "2", "-dname", "CN=localhost", "-ext", "SAN=dns:localhost",
        "-storetype", "PKCS12", "-keystore", keys, "-storepass", STORE_PASSWORD,
        "-keypass", STORE_PASSWORD, "-noprompt")
    runKeytool("-exportcert", "-alias", "fixture", "-keystore", keys,
        "-storepass", STORE_PASSWORD, "-file", cert)
    runKeytool("-importcert", "-alias", "fixture", "-file", cert, "-keystore", trust,
        "-storetype", "PKCS12", "-storepass", STORE_PASSWORD, "-noprompt")
    // This standalone test JVM trusts ONLY the disposable localhost certificate.
    // Production transport does not change trust settings or disable hostname checks.
    System.setProperty("javax.net.ssl.trustStore", trust)
    System.setProperty("javax.net.ssl.trustStorePassword", STORE_PASSWORD)
    System.setProperty("javax.net.ssl.trustStoreType", "PKCS12")
    val store = KeyStore.getInstance("PKCS12")
    Files.newInputStream(Path.of(keys)).use { store.load(it, STORE_PASSWORD.toCharArray()) }
    val manager = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
    manager.init(store, STORE_PASSWORD.toCharArray())
    return SSLContext.getInstance("TLS").apply { init(manager.keyManagers, null, null) }
}

private fun connection(host: String, port: Int, mode: MailTlsMode): TlsMailTransport {
    val endpoint = MailEndpoint(host, port, mode)
    return TlsMailTransport(MailConnection("fixture", USER, USER, endpoint, endpoint))
}

private fun <T> serve(server: ServerSocket, handler: (Socket) -> T): FutureTask<T> {
    server.soTimeout = 15000
    val task = FutureTask {
        server.use { listener ->
            listener.accept().use { socket ->
                socket.soTimeout = 10000
                handler(socket)
            }
        }
    }
    thread(isDaemon = true, name = "mailvori-local-test") { task.run() }
    return task
}

private fun smtpSubmission(tls: SSLContext) {
    val server = tls.serverSocketFactory.createServerSocket(0, 1,
        InetAddress.getByName("127.0.0.1")) as SSLServerSocket
    val port = server.localPort
    val fixture = serve(server) { socket ->
        val input = socket.reader()
        val output = socket.writer()
        output.reply("220 localhost ESMTP fixture")
        check(input.command().startsWith("EHLO ", true))
        output.reply("250-localhost")
        output.reply("250 AUTH LOGIN")
        val auth = input.command()
        check(auth.startsWith("AUTH LOGIN", true))
        if (auth.length > "AUTH LOGIN".length) {
            check(auth.substringAfter("AUTH LOGIN ").trim() == encoded(USER))
        } else {
            output.reply("334 VXNlcm5hbWU6")
            check(input.command() == encoded(USER))
        }
        output.reply("334 UGFzc3dvcmQ6")
        check(input.command() == encoded(SECRET))
        output.reply("235 2.7.0 authenticated")
        check(input.command().startsWith("MAIL FROM:<$USER>", true))
        output.reply("250 sender")
        check(input.command().startsWith("RCPT TO:<recipient@example.test>", true))
        output.reply("250 recipient")
        check(input.command().equals("DATA", true))
        output.reply("354 end with dot")
        val data = mutableListOf<String>()
        while (true) {
            val line = input.command()
            if (line == ".") break
            data.add(line)
            check(data.size < 1000)
        }
        check(data.any { it.contains("fixture-body") })
        output.reply("250 2.0.0 accepted")
        // Angus probes the connection via NOOP (or RSET) from isConnected()
        // before closing. Permit only these harmless housekeeping commands
        // after DATA acceptance, not a second transaction or authentication.
        var closed = false
        repeat(4) {
            if (!closed) {
                when (input.command().uppercase(java.util.Locale.ROOT)) {
                    "NOOP", "RSET" -> output.reply("250 OK")
                    "QUIT" -> {
                        output.reply("221 bye")
                        closed = true
                    }
                    else -> error("Unexpected command after SMTP DATA acceptance")
                }
            }
        }
        check(closed) { "SMTP session did not close with QUIT" }
    }
    val result = connection("localhost", port, MailTlsMode.Implicit)
        .sendPlainText(SECRET, "recipient@example.test", "fixture subject", "fixture-body")
    check(result == DeliveryOutcome.Accepted) { "Expected authenticated SMTP acceptance; got $result" }
    fixture.get(20, TimeUnit.SECONDS)
    println("PASS authenticated TLS SMTP submission to local fixture")
}

private fun smtpMissingStartTls() {
    val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    val port = server.localPort
    val fixture = serve(server) { socket ->
        val input = socket.reader()
        val output = socket.writer()
        output.reply("220 localhost ESMTP fixture")
        check(input.command().startsWith("EHLO ", true))
        // Advertise authentication, intentionally omit STARTTLS.
        output.reply("250-localhost")
        output.reply("250 AUTH LOGIN")
        val next = input.readLine()
        check(next == null || next.equals("QUIT", true)) { "Unexpected plaintext SMTP command" }
        if (next != null) output.reply("221 bye")
    }
    val result = connection("localhost", port, MailTlsMode.StartTls)
        .sendPlainText(SECRET, "recipient@example.test", "fixture", "fixture")
    check(result == DeliveryOutcome.NotSubmitted)
    fixture.get(20, TimeUnit.SECONDS)
    println("PASS mandatory SMTP STARTTLS rejects plaintext authentication")
}

private fun smtpWrongHostname(tls: SSLContext) {
    val server = tls.serverSocketFactory.createServerSocket(0, 1,
        InetAddress.getByName("127.0.0.1")) as SSLServerSocket
    val port = server.localPort
    val fixture = serve(server) { socket ->
        // The trusted certificate is valid for DNS localhost, not IP 127.0.0.1.
        // After the handshake, the client must not send SMTP authentication.
        try {
            val output = socket.writer()
            output.reply("220 localhost ESMTP fixture")
            val next = socket.reader().readLine()
            check(next == null || next.equals("QUIT", true)) { "Client used wrong-host certificate" }
            if (next != null) output.reply("221 bye")
        } catch (_: java.net.SocketException) {
            // Connection reset during rejection is expected.
        } catch (_: javax.net.ssl.SSLException) {
            // Handshake rejection is also acceptable.
        }
    }
    val result = connection("127.0.0.1", port, MailTlsMode.Implicit)
        .sendPlainText(SECRET, "recipient@example.test", "fixture", "fixture")
    check(result == DeliveryOutcome.NotSubmitted)
    fixture.get(20, TimeUnit.SECONDS)
    println("PASS certificate hostname mismatch prevents SMTP submission")
}

private fun imapMissingStartTls() {
    val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    val port = server.localPort
    val fixture = serve(server) { socket ->
        val input = socket.reader()
        val output = socket.writer()
        output.reply("* OK localhost IMAP fixture")
        while (true) {
            val command = input.readLine() ?: break
            val tag = command.substringBefore(' ')
            when (command.substringAfter(' ').substringBefore(' ').uppercase()) {
                "CAPABILITY" -> {
                    output.reply("* CAPABILITY IMAP4rev1 AUTH=PLAIN")
                    output.reply("$tag OK CAPABILITY")
                }
                "LOGOUT" -> {
                    output.reply("* BYE closing")
                    output.reply("$tag OK LOGOUT")
                    break
                }
                else -> error("Unexpected plaintext IMAP command")
            }
        }
    }
    check(runCatching {
        connection("localhost", port, MailTlsMode.StartTls).listInbox(SECRET)
    }.isFailure)
    fixture.get(20, TimeUnit.SECONDS)
    println("PASS mandatory IMAP STARTTLS rejects plaintext authentication")
}

fun main() {
    val dir = Files.createTempDirectory("mailvori-tls-fixture-")
    try {
        val tls = createTlsFixture(dir)
        smtpSubmission(tls)
        smtpMissingStartTls()
        smtpWrongHostname(tls)
        imapMissingStartTls()
        println("PASS four loopback protocol integration scenarios")
    } finally {
        dir.toFile().deleteRecursively()
    }
}
