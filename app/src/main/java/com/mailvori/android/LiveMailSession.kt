package com.mailvori.android

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mailvori.model.DeliveryOutcome
import com.mailvori.model.InboxHeader
import com.mailvori.model.MailConnection
import com.mailvori.model.MailEndpoint
import com.mailvori.model.MailTlsMode
import com.mailvori.model.TlsMailTransport
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Explicit single-account test session, separated from seeded preview mail.
 * No saved state, credential files, background sync or automatic retries.
 * Use disposable mailboxes only until runtime/security validation completes.
 */
@Composable
internal fun LiveMailSession(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val window = activity?.window
        val alreadySecure = window?.attributes?.flags?.let {
            it and WindowManager.LayoutParams.FLAG_SECURE != 0
        } ?: false
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!alreadySecure) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val accountId = remember { UUID.randomUUID().toString() }
    var address by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var incomingHost by remember { mutableStateOf("") }
    var incomingPort by remember { mutableStateOf("993") }
    var incomingUpgrade by remember { mutableStateOf(false) }
    var outgoingHost by remember { mutableStateOf("") }
    var outgoingPort by remember { mutableStateOf("465") }
    var outgoingUpgrade by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    var connection by remember { mutableStateOf<MailConnection?>(null) }
    var headers by remember { mutableStateOf<List<InboxHeader>>(emptyList()) }
    var selected by remember { mutableStateOf<InboxHeader?>(null) }
    var reader by remember { mutableStateOf<String?>(null) }
    var recipient by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var composing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var uncertain by remember { mutableStateOf(false) }

    fun configure(): MailConnection = MailConnection(
        accountId, address.trim(), username.ifBlank { address.trim() }.trim(),
        MailEndpoint(incomingHost.trim(), incomingPort.toInt(),
            if (incomingUpgrade) MailTlsMode.StartTls else MailTlsMode.Implicit),
        MailEndpoint(outgoingHost.trim(), outgoingPort.toInt(),
            if (outgoingUpgrade) MailTlsMode.StartTls else MailTlsMode.Implicit)
    )

    // Capture the password for one explicitly initiated operation only. Never
    // put it in a SavedStateHandle, preferences, logs, or navigation arguments.
    fun <T> perform(action: (String) -> T, success: (T) -> Unit) {
        if (busy || secret.isEmpty()) return
        val password = secret
        secret = ""
        busy = true
        status = "Operation in progress"
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action(password) }
                success(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Server exception text can contain private account data.
                status = "Operation failed. Verify credentials, server settings and TLS. No automatic retry."
            } finally {
                busy = false
            }
        }
    }

    fun refresh(config: MailConnection) {
        perform({ password -> TlsMailTransport(config).listInbox(password) }) { items ->
            connection = config
            headers = items
            selected = null
            reader = null
            status = "Inbox refreshed: ${items.size} recent messages"
        }
    }

    fun leave() {
        if (busy) return
        secret = ""
        when {
            composing -> composing = false
            selected != null -> { selected = null; reader = null }
            else -> onBack()
        }
    }
    BackHandler { leave() }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { leave() }, enabled = !busy) { Text("Back") }
            Text("Live mail experiment", style = MaterialTheme.typography.headlineSmall)
        }
        Text("Disposable test accounts only. One account, plain text, no saved credentials or offline mail.",
            style = MaterialTheme.typography.bodySmall)
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        val config = connection
        if (config == null) {
            OutlinedTextField(address, { address = it.take(320) }, label = { Text("Email address") },
                singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(username, { username = it.take(320) }, label = { Text("Username (optional)") },
                singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            Text("Incoming IMAP")
            OutlinedTextField(incomingHost, { incomingHost = it.take(253) }, label = { Text("IMAP hostname") },
                singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(incomingPort, { incomingPort = it.filter(Char::isDigit).take(5) }, label = { Text("IMAP port") },
                singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(incomingUpgrade, { incomingUpgrade = it; incomingPort = if (it) "143" else "993" }, enabled = !busy)
                Text("IMAP mandatory STARTTLS (otherwise implicit TLS)")
            }
            Text("Outgoing SMTP")
            OutlinedTextField(outgoingHost, { outgoingHost = it.take(253) }, label = { Text("SMTP hostname") },
                singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(outgoingPort, { outgoingPort = it.filter(Char::isDigit).take(5) }, label = { Text("SMTP port") },
                singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(outgoingUpgrade, { outgoingUpgrade = it; outgoingPort = if (it) "587" else "465" }, enabled = !busy)
                Text("SMTP mandatory STARTTLS (otherwise implicit TLS)")
            }
        } else {
            Text(config.address, style = MaterialTheme.typography.titleMedium)
        }

        OutlinedTextField(secret, { secret = it.take(4096) }, label = { Text("Test account password / app password") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Text("Re-enter the credential for each network operation. It is not persisted.",
            style = MaterialTheme.typography.bodySmall)
        val canAct = !busy && secret.isNotEmpty()

        when {
            config == null -> Button(enabled = canAct, onClick = {
                val candidate = try { configure() } catch (_: Exception) { null }
                if (candidate == null) {
                    secret = ""
                    status = "Invalid email or server configuration."
                } else refresh(candidate)
            }) { Text("Authenticate and load inbox") }
            composing -> {
                OutlinedTextField(recipient, { recipient = it.take(320) }, label = { Text("To") },
                    singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subject, { subject = it.take(998) }, label = { Text("Subject") },
                    singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it.take(65536) }, label = { Text("Plain text message") },
                    enabled = !busy, modifier = Modifier.fillMaxWidth(), minLines = 4)
                if (uncertain) Text("Previous submission is uncertain. Check the recipient/server before starting another session. Sending is disabled here.")
                Button(enabled = canAct && recipient.isNotBlank() && !uncertain, onClick = {
                    val to = recipient
                    val title = subject
                    val message = body
                    perform({ password -> TlsMailTransport(config).sendPlainText(password, to, title, message) }) { result ->
                        when (result) {
                            DeliveryOutcome.Accepted -> {
                                status = "SMTP server accepted the message. Final delivery is not confirmed."
                                recipient = ""; subject = ""; body = ""; composing = false
                            }
                            DeliveryOutcome.NotSubmitted -> status = "Connection or authentication failed before submission."
                            DeliveryOutcome.Uncertain -> {
                                uncertain = true
                                status = "Submission uncertain. Do not resend automatically."
                            }
                        }
                    }
                }) { Text("Submit email") }
            }
            selected != null -> {
                val header = selected!!
                Text(header.subject.ifBlank { "(no subject)" }, style = MaterialTheme.typography.titleLarge)
                Text(header.sender)
                Button(enabled = canAct, onClick = {
                    check(header.accountId == config.accountId)
                    perform({ password -> TlsMailTransport(config).readPlainText(password, header.uidValidity, header.uid) }) {
                        reader = it
                        status = "Plain-text message loaded"
                    }
                }) { Text("Read plain text") }
                reader?.let { Text(it) }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = canAct, onClick = { refresh(config) }) { Text("Refresh live inbox") }
                    OutlinedButton(enabled = !busy, onClick = { secret = ""; composing = true }) { Text("New live message") }
                }
                if (headers.isEmpty()) Text("No messages returned")
                headers.forEach { header ->
                    HorizontalDivider()
                    TextButton(enabled = !busy, onClick = {
                        secret = ""; selected = header; reader = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(header.subject.ifBlank { "(no subject)" })
                            Text(header.sender, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
