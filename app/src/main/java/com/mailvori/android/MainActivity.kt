package com.mailvori.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mailvori.model.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[MailvoriState::class.java]
        val liveState = ViewModelProvider(this)[LiveMailState::class.java]
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if(dark) darkColorScheme(primary=Color(0xFFA8C4E6)) else lightColorScheme(primary=Color(0xFF405B78))) {
                if(liveState.isOpen) LiveMailSession(liveState) else Mailvori(state) { liveState.open() }
            }
        }
    }
}
private val accounts = listOf(Account("a","alex@example.com","Gmail (demo)"),Account("b","work@example.org","Work server (demo)"),Account("c","hello@example.net","Outlook (demo)"))
private val sample = listOf(
    Message("a","1","Sarah Mitchell","Interview invitation","We would like to schedule an interview with you.",6,setOf("Primary","Job Applications")),
    Message("b","1","IT Support","New sign-in detected","Please review the new sign-in on your work account.",5,setOf("Primary","Updates")),
    Message("b","2","Alex Morgan","Project documentation","Here are the updated project documents.",4,setOf("Primary"),attachment=true),
    Message("c","1","Community","New connection","Your invitation was accepted.",3,setOf("Social"),unread=false),
    Message("a","2","Bookshop","Weekend offers","Explore this week's offers.",2,setOf("Promotions"),unread=false),
    Message("c","2","Billing","Your receipt","Your monthly receipt is ready.",1,setOf("Updates","Finance"),unread=false))

// Retain preview state across Activity recreation without a SavedStateHandle.
// This does not provide durable storage or process-death recovery.
class MailvoriState : ViewModel() {
    private val mailboxStore: MailboxStore = InMemoryMailboxStore(accounts, sample)
    private fun mailboxSnapshot() = accounts.flatMap { mailboxStore.open(it.id).list() }
    var messages by mutableStateOf(mailboxSnapshot())
        private set

    fun markRead(key: Pair<String, String>) {
        require(key.first in selected) { "Account is not selected" }
        mailboxStore.open(key.first).setUnread(key.second, false)
        messages = mailboxSnapshot()
    }

    fun toggleStar(key: Pair<String, String>) {
        require(key.first in selected) { "Account is not selected" }
        val mailbox = mailboxStore.open(key.first)
        val message = requireNotNull(mailbox.read(key.second))
        mailbox.setStarred(key.second, !message.starred)
        messages = mailboxSnapshot()
    }
    val all = accounts.map { it.id }.toSet()
    var selected by mutableStateOf(all)
    var groups by mutableStateOf(listOf(AccountGroup("Personal", emptySet()), AccountGroup("Work",emptySet())))
    var category by mutableStateOf<String?>("Primary")
    var categories by mutableStateOf(listOf("Primary","Promotions","Social","Updates","Job Applications","Finance"))
    var search by mutableStateOf("")
    var filter by mutableStateOf(Filter.All)
    var sort by mutableStateOf(Sort.Newest)
    var panel by mutableStateOf("")
    var opened by mutableStateOf<Pair<String,String>?>(null)
    var composing by mutableStateOf(false)
    var from by mutableStateOf(accounts.first().id)
    var recipient by mutableStateOf("")
    var subject by mutableStateOf("")
    var body by mutableStateOf("")
    var groupName by mutableStateOf("")
    var categoryName by mutableStateOf("")
    var pending by mutableStateOf(all)
}

@Composable private fun Mailvori(state: MailvoriState, openLive: () -> Unit): Unit = with(state) {
    val current = messages.find { it.key == opened }
    BackHandler(enabled = panel.isNotEmpty() || opened != null || composing) { when { panel.isNotEmpty() -> panel=""; composing -> composing=false; else -> opened=null } }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=16.dp,vertical=12.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("MAILVORI  /  DEVELOPMENT PREVIEW", style=MaterialTheme.typography.labelSmall, color=MaterialTheme.colorScheme.primary)
            when {
                composing -> {
                    Row(verticalAlignment=Alignment.CenterVertically) { TextButton(onClick={composing=false}) { Text("Back") }; Text("New message",style=MaterialTheme.typography.headlineSmall) }
                    Text("From",style=MaterialTheme.typography.labelMedium)
                    accounts.forEach { a -> Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(selected=from==a.id,onClick={from=a.id}); Text(a.address) } }
                    OutlinedTextField(recipient,{recipient=it},label={Text("To")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                    OutlinedTextField(subject,{subject=it},label={Text("Subject")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                    OutlinedTextField(body,{body=it},label={Text("Message")},modifier=Modifier.fillMaxWidth().weight(1f))
                    Text("In-memory demo draft. Sending and persistent storage are not implemented.",style=MaterialTheme.typography.bodySmall)
                }
                current != null -> {
                    Row { TextButton(onClick={opened=null}) { Text("Back") }; Spacer(Modifier.weight(1f)); TextButton(onClick={toggleStar(current.key)}){Text(if(current.starred) "Unstar" else "Star")} }
                    Text(current.subject,style=MaterialTheme.typography.headlineSmall)
                    Text(current.sender,fontWeight=FontWeight.Bold)
                    Text(accounts.first { it.id==current.accountId }.address,style=MaterialTheme.typography.bodySmall)
                    HorizontalDivider(); Text(current.body,modifier=Modifier.weight(1f));
                    Button(onClick={from=current.accountId;subject="Re: ${current.subject}";recipient="";body="";opened=null;composing=true}) { Text("Reply (draft only)") }
                }
                else -> {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick={panel="categories"}){Text("Menu")}; Text("Inbox",style=MaterialTheme.typography.headlineSmall); Spacer(Modifier.weight(1f)); TextButton(onClick={pending=selected;panel="accounts"}){Text(when { selected==all -> "All accounts"; selected.size==1 -> "1 account"; else -> "${selected.size} accounts" })}
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) { OutlinedTextField(search,{search=it},label={Text("Search selected mail")},singleLine=true,modifier=Modifier.weight(1f)); TextButton(onClick={panel="filters"}){Text("Filter")}}
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected=category==null,onClick={category=null},label={Text("All mail")}); categories.forEach { c -> FilterChip(selected=category==c,onClick={category=c},label={Text(c)}) }
                    }
                    Text("${filter.name} · ${sort.name}",style=MaterialTheme.typography.labelSmall)
                    val visible=selectMessages(messages,InboxQuery(selected,category,search,filter,sort))
                    if(visible.isEmpty()) Text("No matching messages",modifier=Modifier.weight(1f)) else LazyColumn(Modifier.weight(1f)) {
                        items(visible,key={ "${it.accountId}:${it.id}" }) { m ->
                            Row(Modifier.fillMaxWidth().clickable { markRead(m.key);opened=m.key }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(m.sender,fontWeight=if(m.unread) FontWeight.Bold else FontWeight.Normal); Text(m.subject,maxLines=1,overflow=TextOverflow.Ellipsis); Text(m.body,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall); Text(accounts.first{it.id==m.accountId}.address,style=MaterialTheme.typography.labelSmall) }
                                TextButton(onClick={toggleStar(m.key)}){Text(if(m.starred) "★" else "☆")}
                            }; HorizontalDivider()
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { TextButton(onClick=openLive) { Text("Live mail test") }; Button(onClick={from=accounts.first{it.id in selected}.id;recipient="";subject="";body="";composing=true}){Text("Compose")}}
                }
            }
        }
    }
    if(panel=="accounts") {
        AlertDialog(onDismissRequest={panel=""},title={Text("View accounts")},text={Column(Modifier.verticalScroll(rememberScrollState())) {
            TextButton(onClick={pending=all}) { Text("All accounts") }
            groups.forEach { g -> TextButton(enabled=g.members.isNotEmpty(),onClick={pending=g.members}){Text("${g.name} (${g.members.size})")} }
            accounts.forEach { a -> Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=a.id in pending,onCheckedChange={pending=if(it) pending+a.id else pending-a.id},modifier=Modifier.semantics { contentDescription="Include ${a.address}" }); Text(a.address)} }
            OutlinedTextField(groupName,{groupName=it},label={Text("Optional group name")},singleLine=true)
            TextButton(enabled=groupName.isNotBlank()&&pending.isNotEmpty(),onClick={val n=groupName.trim();groups=groups.filterNot{it.name.equals(n,true)}+AccountGroup(n,pending);groupName=""}){Text("Save selection as group")}
        }},confirmButton={TextButton(enabled=pending.isNotEmpty(),onClick={selected=pending;panel=""}){Text("Apply")}},dismissButton={TextButton(onClick={panel=""}){Text("Cancel")}})
    }
    if(panel=="filters") AlertDialog(onDismissRequest={panel=""},title={Text("Filter and sort")},text={Column { Filter.entries.forEach { f -> Row(verticalAlignment=Alignment.CenterVertically){RadioButton(filter==f,{filter=f});Text(f.name)} }; HorizontalDivider(); Sort.entries.forEach { s -> Row(verticalAlignment=Alignment.CenterVertically){RadioButton(sort==s,{sort=s});Text(s.name)} } }},confirmButton={TextButton(onClick={panel=""}){Text("Done")}})
    if(panel=="categories") AlertDialog(onDismissRequest={panel=""},title={Text("Categories")},text={Column(Modifier.verticalScroll(rememberScrollState())) {
        categories.forEach { c -> TextButton(onClick={category=c;panel=""}){Text(c)} }
        OutlinedTextField(categoryName,{categoryName=it},label={Text("New category")},singleLine=true)
        TextButton(enabled=categoryName.isNotBlank()&&categories.none{it.equals(categoryName.trim(),true)},onClick={categories=categories+categoryName.trim();categoryName=""}){Text("Create category")}
    }},confirmButton={TextButton(onClick={panel=""}){Text("Done")}})
}
