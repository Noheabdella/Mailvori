package com.mailvori.android

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Explicit single-account test session, separated from seeded preview mail.
 * No saved credential, background sync or automatic retry. The user sees
 * an authentication dialog for each network operation, not a password field
 * mixed into message reading. Use disposable mailboxes only.
 */
@Composable internal fun LiveMailSession(state:LiveMailState):Unit=with(state) {
    val activity=LocalActivity.current
    DisposableEffect(activity) {
        val window=activity?.window
        val alreadySecure=window?.attributes?.flags?.let { it and WindowManager.LayoutParams.FLAG_SECURE != 0 } ?: false
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if(!alreadySecure)window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    // The password and pending credential dialog are never saved or restored.
    var secret by remember { mutableStateOf("") }
    var operation by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    fun prompt(action:String) { if(!busy){secret="";operation=action} }
    fun leave() {
        if(busy)return
        secret="";operation=""
        when {
            composing->composing=false
            selected!=null->{selected=null;reader=null}
            else->close()
        }
    }
    BackHandler {
        if(operation.isNotEmpty()){operation="";secret=""} else leave()
    }
    val config=connection
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
            MailAction("back","Back",enabled=!busy,onClick={leave()})
            Column(Modifier.weight(1f)) {
                Text(when{config==null->"Add account";composing->"New message";selected!=null->"Message";else->"Inbox"},style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(config==null)"Live mail experiment" else config.address,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            if(config!=null && composing) {
                MailAction("send","Send",enabled=!busy&&!uncertain&&recipient.isNotBlank()){prompt("send")}
            } else if(config!=null && selected==null) {
                MailAction("refresh","Refresh inbox",enabled=!busy){prompt("refresh")}
            }
        }
        HorizontalDivider()
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotEmpty())Surface(color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth()) {
            Text(status,Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall)
        }
        if(uncertain)Surface(color=MaterialTheme.colorScheme.errorContainer,modifier=Modifier.fillMaxWidth()) {
            Text("A previous submission may have succeeded. Sending is disabled for this session. Check the server before trying again after restart.",
                Modifier.padding(12.dp),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodySmall)
        }
        when {
            config==null -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Connect your mailbox",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                Text("Manual secure IMAP/SMTP. Disposable test accounts only. Mail and credentials are not saved.",style=MaterialTheme.typography.bodyMedium)
                OutlinedTextField(address,{address=it.take(320)},label={Text("Email address")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email))
                OutlinedTextField(username,{username=it.take(320)},label={Text("Username (optional)")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                HorizontalDivider(Modifier.padding(vertical=4.dp))
                Text("Incoming mail · IMAP",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                OutlinedTextField(incomingHost,{incomingHost=it.take(253)},label={Text("IMAP hostname")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(incomingPort,{incomingPort=it.filter(Char::isDigit).take(5)},label={Text("IMAP port")},singleLine=true,enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(incomingUpgrade,{incomingUpgrade=it;incomingPort=if(it)"143" else "993"},enabled=!busy);Text("Require STARTTLS (otherwise implicit TLS)")}
                HorizontalDivider()
                Text("Outgoing mail · SMTP",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                OutlinedTextField(outgoingHost,{outgoingHost=it.take(253)},label={Text("SMTP hostname")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(outgoingPort,{outgoingPort=it.filter(Char::isDigit).take(5)},label={Text("SMTP port")},singleLine=true,enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(outgoingUpgrade,{outgoingUpgrade=it;outgoingPort=if(it)"587" else "465"},enabled=!busy);Text("Require STARTTLS (otherwise implicit TLS)")}
                Button(onClick={prompt("connect")},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Connect securely")}
            }
            composing -> {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){Text("From",Modifier.width(64.dp),style=MaterialTheme.typography.labelLarge);Text(config.address,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)}
                    HorizontalDivider()
                    OutlinedTextField(recipient,{recipient=it.take(320)},label={Text("To")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth().padding(vertical=6.dp),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email))
                    OutlinedTextField(subject,{subject=it.take(998)},label={Text("Subject")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth().padding(vertical=6.dp))
                    TextField(body,{body=it.take(65536)},modifier=Modifier.fillMaxWidth().heightIn(min=180.dp),placeholder={Text("Write your message…")},enabled=!busy,colors=mailFieldColors())
                }
                HorizontalDivider()
                Text("Single recipient · plain text · not saved after process exit.",Modifier.padding(16.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            selected!=null -> {
                val header=selected!!
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Text(header.subject.ifBlank{"(No subject)"},style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                    Text(header.sender,Modifier.padding(top=18.dp),fontWeight=FontWeight.SemiBold)
                    Text("to "+config.address,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(Modifier.padding(vertical=18.dp))
                    if(reader==null)Button(onClick={prompt("read")},enabled=!busy){Text("Load message")}
                    else Text(reader.orEmpty(),style=MaterialTheme.typography.bodyLarge)
                }
                // A safe reply requires verified structured recipient addresses; not offered yet.
                HorizontalDivider()
                Text("Plain text only · reply and forward require further integration.",Modifier.padding(16.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                OutlinedTextField(search,{search=it},placeholder={Text("Search loaded mail")},singleLine=true,leadingIcon={MailGlyph("search")},modifier=Modifier.fillMaxWidth().padding(16.dp),shape=androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                val visible=headers.filter { search.isBlank()||it.sender.contains(search,true)||it.subject.contains(search,true) }
                Text("${visible.size} recent messages",Modifier.padding(horizontal=20.dp,vertical=4.dp),style=MaterialTheme.typography.labelMedium)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if(visible.isEmpty())Text("No messages to show",Modifier.align(Alignment.Center),style=MaterialTheme.typography.bodyMedium)
                    else LazyColumn(contentPadding=PaddingValues(bottom=96.dp)){
                        items(visible,key={"${it.uidValidity}:${it.uid}"}){header->
                            Row(Modifier.fillMaxWidth().clickable(enabled=!busy){selected=header;reader=null;prompt("read")}.padding(horizontal=16.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically){
                                MailGlyph("mail",size=28);Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f)){Text(header.sender,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(header.subject.ifBlank{"(No subject)"},maxLines=2,overflow=TextOverflow.Ellipsis)}
                            }
                            HorizontalDivider(Modifier.padding(start=60.dp))
                        }
                    }
                    if(!busy)ExtendedFloatingActionButton(onClick={composing=true},modifier=Modifier.align(Alignment.BottomEnd).padding(20.dp),icon={MailGlyph("edit",tint=MaterialTheme.colorScheme.onPrimaryContainer)},text={Text("Compose")})
                }
            }
        }
    }
    if(operation.isNotEmpty())AlertDialog(
        onDismissRequest={secret="";operation=""},title={Text(when(operation){"send"->"Submit email";"read"->"Load message";"refresh"->"Refresh inbox";else->"Authenticate account"})},
        text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Enter the test account password for this operation. It is not persisted.")
            OutlinedTextField(secret,{secret=it.take(4096)},label={Text("Password / app password")},singleLine=true,modifier=Modifier.fillMaxWidth(),visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
            if(operation=="send")Text("The SMTP server may accept this message. Do not retry if delivery becomes uncertain.",style=MaterialTheme.typography.bodySmall)
        }},
        confirmButton={TextButton(enabled=secret.isNotEmpty()&&!busy,onClick={
            val password=secret;val action=operation;secret="";operation=""
            when(action){
                "connect"->{val candidate=try{configure()}catch(_:Exception){null};if(candidate==null)status="Invalid email or server configuration." else refresh(candidate,password)}
                "refresh"->config?.let{refresh(it,password)}
                "read"->if(config!=null)selected?.let{read(config,it,password)}
                "send"->if(config!=null&&!uncertain)submit(config,password)
            }
        }){Text(if(operation=="send")"Submit email" else "Continue")}},
        dismissButton={TextButton(onClick={secret="";operation=""}){Text("Cancel")}}
    )
}
