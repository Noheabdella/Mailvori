import com.mailvori.model.*

fun checkTransportPolicy() {
    val implicit = MailEndpoint("mail.example.test", 993, MailTlsMode.Implicit)
    val upgrade = MailEndpoint("smtp.example.test", 587, MailTlsMode.StartTls)
    val connection = MailConnection("test", "alice@example.test", "alice@example.test", implicit, upgrade)
    check(connection.accountId == "test")
    for ((protocol, endpoint) in listOf("imaps" to implicit, "smtp" to upgrade,
        "imap" to upgrade, "smtps" to implicit)) {
        val props = transportProperties(protocol, endpoint)
        val prefix = "mail.$protocol."
        check(props.getProperty(prefix + "ssl.checkserveridentity") == "true")
        check(props.getProperty(prefix + "ssl.enable") == (endpoint.tls == MailTlsMode.Implicit).toString())
        check(props.getProperty(prefix + "starttls.required") == (endpoint.tls == MailTlsMode.StartTls).toString())
        check(props.getProperty(prefix + "starttls.enable") == (endpoint.tls == MailTlsMode.StartTls).toString())
        check(props.getProperty(prefix + "ssl.protocols") == "TLSv1.3 TLSv1.2")
        check(props.getProperty(prefix + "ssl.trust") == null)
        check(props.getProperty("mail.debug") == "false")
        check(props.getProperty(prefix + "connectiontimeout") == "15000")
        check(props.getProperty(prefix + "timeout") == "15000")
        check(props.getProperty(prefix + "writetimeout") == "15000")
    }
    check(runCatching { transportProperties("smtp", implicit) }.isFailure)
    check(runCatching { transportProperties("pop3", upgrade) }.isFailure)
    for (host in listOf("", "https://host.test", "user@host.test", "host.test/else", "-bad.test", "a..b", "a\n.test")) {
        check(runCatching { MailEndpoint(host, 993, MailTlsMode.Implicit) }.isFailure)
    }
    check(runCatching { MailEndpoint("mail.example.test", 0, MailTlsMode.Implicit) }.isFailure)
    check(runCatching { MailEndpoint("mail.example.test", 65536, MailTlsMode.Implicit) }.isFailure)
    for (address in listOf("bad", "A <a@example.test>", "a@example.test,b@example.test", "a@example.test\r\nBcc:b@example.test")) {
        check(runCatching { checkedAddress(address) }.isFailure)
    }
    check(checkedAddress("alice@example.test").address == "alice@example.test")
    val transport = TlsMailTransport(connection)
    // These invalid inputs fail locally before any network connection.
    check(runCatching { transport.listInbox("", 25) }.isFailure)
    check(runCatching { transport.listInbox("fixture", 101) }.isFailure)
    check(runCatching { transport.readPlainText("fixture", 0, 1) }.isFailure)
    check(runCatching { transport.sendPlainText("fixture", "bad", "test", "test") }.isFailure)
    check(runCatching { transport.sendPlainText("fixture", "alice@example.test", "test\r\nBcc:b@example.test", "test") }.isFailure)
    println("PASS TLS transport policy and pre-network input validation")
    println("NOT RUN: actual authenticated TLS IMAP/SMTP exchange and Android runtime integration")
}
