package com.mailvori.android

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Explicit single-account test session, separated from seeded preview mail.
 * No durable saved state, credential files, background sync or automatic retries.
 * Use disposable mailboxes only until runtime/security validation completes.
 */
@Composable
internal fun LiveMailSession(state: LiveMailState): Unit = with(state) {
    val activity = LocalActivity.current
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

    // Do not restore the credential on recreation.
    var secret by remember { mutableStateOf("") }
    fun consumeSecret(): String = secret.also { secret = "" }

    fun leave() {
        if (busy) return
        secret = ""
        when {
            composing -> composing = false
            selected != null -> { selected = null; reader = null }
            else -> close()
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
        Text("Disposable test accounts only. One account, plain text, no saved credentials or offline mail. After process restart, check the server before resending.",
            style = MaterialTheme.typography.bodySmall)
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)
        if (uncertain) Text("A prior submission may have succeeded. Sending is disabled for this session.")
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
                } else refresh(candidate, consumeSecret())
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
                    submit(config, consumeSecret())
                }) { Text("Submit email") }
            }
            selected != null -> {
                val header = selected!!
                Text(header.subject.ifBlank { "(no subject)" }, style = MaterialTheme.typography.titleLarge)
                Text(header.sender)
                Button(enabled = canAct, onClick = {
                    read(config, header, consumeSecret())
                }) { Text("Read plain text") }
                reader?.let { Text(it) }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = canAct, onClick = { refresh(config, consumeSecret()) }) { Text("Refresh live inbox") }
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
