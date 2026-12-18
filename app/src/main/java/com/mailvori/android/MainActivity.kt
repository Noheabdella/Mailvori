@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mailvori.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.core.view.WindowCompat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mailvori.model.*
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[MailvoriState::class.java]
        val liveState = ViewModelProvider(this)[LiveMailState::class.java]
        setContent {
            val dark = when (state.appearance) {
                "Light" -> false
                "Dark" -> true
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                val controller=WindowCompat.getInsetsController(window,window.decorView)
                controller.isAppearanceLightStatusBars=!dark
                controller.isAppearanceLightNavigationBars=!dark
            }
            MaterialTheme(colorScheme = if (dark) darkColorScheme(
                primary = Color(0xFF82DBCE), onPrimary = Color(0xFF00382F),
                primaryContainer = Color(0xFF124E45), onPrimaryContainer = Color(0xFFB9F4E9),
                secondary = Color(0xFFB2D0CB), onSecondary = Color(0xFF203634),
                secondaryContainer = Color(0xFF25443F), onSecondaryContainer = Color(0xFFC7E7E0),
                surfaceContainerLow = Color(0xFF172327), surfaceContainer = Color(0xFF1D2C30),
                surfaceContainerHigh = Color(0xFF29383C), surfaceContainerHighest = Color(0xFF35454B),
                background = Color(0xFF11191D), surface = Color(0xFF11191D),
                surfaceVariant = Color(0xFF243238), onSurfaceVariant = Color(0xFFB5C6CA),
                outlineVariant = Color(0xFF35454B)
            ) else lightColorScheme(
                primary = Color(0xFF146D61), onPrimary = Color.White,
                primaryContainer = Color(0xFFD3F1EA), onPrimaryContainer = Color(0xFF123D35),
                secondary = Color(0xFF426761), onSecondary = Color.White,
                secondaryContainer = Color(0xFFD8EBE5), onSecondaryContainer = Color(0xFF123D35),
                surfaceContainerLow = Color(0xFFF2F7F5), surfaceContainer = Color(0xFFEDF3F0),
                surfaceContainerHigh = Color(0xFFE6EFEB), surfaceContainerHighest = Color(0xFFDEE9E5),
                background = Color(0xFFFAFCFB), surface = Color(0xFFFAFCFB),
                surfaceVariant = Color(0xFFE8F0EF), onSurfaceVariant = Color(0xFF405452),
                outlineVariant = Color(0xFFD2DEDB)
            )) {
                Surface(Modifier.fillMaxSize()) {
                    if (liveState.isOpen) LiveMailSession(liveState) else Mailvori(state) { liveState.open() }
                }
            }
        }
    }
}

internal val demoAccounts = listOf(
    Account("a", "alex@example.com", "Personal"),
    Account("b", "work@example.org", "Work"),
    Account("c", "hello@example.net", "Other")
)
private val sample = listOf(
    Message("a","1","Sarah Mitchell","Interview invitation","We would like to schedule an interview with you.",16,setOf("Primary","Job Applications")),
    Message("b","1","IT Support","New sign-in detected","Please review the new sign-in on your work account.",15,setOf("Primary","Updates")),
    Message("b","2","Alex Morgan","Project documentation","Here are the updated project documents.",14,setOf("Primary"),attachment=true),
    Message("c","1","Community","New connection","Your invitation was accepted.",13,setOf("Social"),unread=false),
    Message("a","2","Bookshop","Weekend offers","Explore this week's offers.",12,setOf("Promotions"),unread=false),
    Message("c","2","Billing","Your receipt","Your monthly receipt is ready.",11,setOf("Updates","Finance"),unread=false),
    Message("b","3","Nora Patel","Notes from our meeting","Thanks for the discussion. I have summarized the next steps.",10,setOf("Primary")),
    Message("a","3","Jordan Lee","Coffee next week?","Let me know which day works for you.",9,setOf("Primary"),unread=false),
    Message("a","4","Travel Desk","Your itinerary","Your upcoming reservation details are ready.",8,setOf("Updates"),unread=false),
    Message("b","4","Design Team","Weekly roundup","Here is what we worked on this week.",7,setOf("Primary"),unread=false),
    Message("c","3","Studio Journal","New issue available","This month's edition is ready to read.",6,setOf("Promotions"),unread=false),
    Message("a","5","Avery Chen","Thank you!","It was lovely catching up yesterday.",5,setOf("Primary"),unread=false)
)

internal enum class Folder(val title: String, val icon: String) {
    Inbox("Inbox","inbox"), Starred("Starred","star"), Drafts("Drafts","edit"),
    Sent("Sent","send"), Archive("Archive","archive"), Trash("Trash","trash")
}
private fun isDemoAddress(value: String): Boolean {
    val parts = value.split('@')
    return parts.size == 2 && parts[0].isNotBlank() && parts[1].contains('.') &&
        parts[1].split('.').all { it.isNotBlank() } && value.none { it.isWhitespace() }
}
internal data class DemoDraft(
    val id: String = UUID.randomUUID().toString(), val account: String,
    val to: String = "", val cc: String = "", val bcc: String = "",
    val subject: String = "", val body: String = ""
) {
    fun hasContent() = listOf(to, cc, bcc, subject, body).any { it.isNotBlank() }
    fun validRecipients() = to.isNotBlank() && listOf(to,cc,bcc).filter { it.isNotBlank() }
        .flatMap { it.split(",") }.all { isDemoAddress(it.trim()) }
}

// All actions here are scoped to fictional sample mail, never the live session.
// The ViewModel retains state across configuration changes, NOT process death.
internal class MailvoriState : ViewModel() {
    private val mailboxStore: MailboxStore = InMemoryMailboxStore(demoAccounts, sample)
    private fun snapshot() = demoAccounts.flatMap { mailboxStore.open(it.id).list() }
    var messages by mutableStateOf(snapshot())
        private set
    val all = demoAccounts.map { it.id }.toSet()
    var selected by mutableStateOf(all)
    var groups by mutableStateOf(listOf(AccountGroup("Personal", setOf("a","c")), AccountGroup("Work",setOf("b"))))
    var category by mutableStateOf<String?>(null)
    var categories by mutableStateOf(listOf("Primary","Promotions","Social","Updates","Job Applications","Finance"))
    var search by mutableStateOf("")
    var filter by mutableStateOf(Filter.All)
    var sort by mutableStateOf(Sort.Newest)
    var panel by mutableStateOf("")
    var moveKeys by mutableStateOf<Set<Pair<String,String>>>(emptySet())
    var opened by mutableStateOf<Pair<String,String>?>(null)
    var folder by mutableStateOf(Folder.Inbox)
        private set
    private var locations by mutableStateOf<Map<Pair<String,String>,Folder>>(emptyMap())
    var checked by mutableStateOf<Set<Pair<String,String>>>(emptySet())
    var draft by mutableStateOf<DemoDraft?>(null)
    var drafts by mutableStateOf<List<DemoDraft>>(emptyList())
        private set
    var sent by mutableStateOf<List<DemoDraft>>(emptyList())
        private set
    var sentOpened by mutableStateOf<DemoDraft?>(null)
    var groupName by mutableStateOf("")
    var categoryName by mutableStateOf("")
    var pending by mutableStateOf(all)
    var appearance by mutableStateOf("System")

    fun location(key: Pair<String,String>) = locations[key] ?: Folder.Inbox
    fun visible(): List<Message> {
        val candidates = messages.filter { m -> when (folder) {
            Folder.Inbox -> location(m.key) == Folder.Inbox
            Folder.Starred -> m.starred && location(m.key) != Folder.Trash
            Folder.Archive -> location(m.key) == Folder.Archive
            Folder.Trash -> location(m.key) == Folder.Trash
            else -> false
        } }
        return selectMessages(candidates, InboxQuery(selected, if(folder == Folder.Inbox) category else null, search, filter, sort))
    }
    fun navigate(destination: Folder, label: String? = null) {
        folder = destination; category = label; search = ""; filter = Filter.All
        checked = emptySet(); opened = null; sentOpened = null
    }
    fun markRead(key: Pair<String,String>, unread: Boolean = false) {
        require(key.first in selected)
        mailboxStore.open(key.first).setUnread(key.second, unread)
        messages = snapshot()
    }
    fun toggleStar(key: Pair<String, String>) {
        require(key.first in selected)
        val mailbox = mailboxStore.open(key.first)
        val message = requireNotNull(mailbox.read(key.second))
        mailbox.setStarred(key.second, !message.starred)
        messages = snapshot()
    }
    fun move(keys: Set<Pair<String,String>>, destination: Folder): Map<Pair<String,String>,Folder> {
        require(destination in setOf(Folder.Inbox,Folder.Archive,Folder.Trash))
        require(keys.all { key -> key.first in selected && messages.any { it.key == key } })
        val previous = keys.associateWith(::location)
        locations = locations + keys.associateWith { destination }
        checked = emptySet(); opened = null
        return previous
    }
    fun undoMove(previous: Map<Pair<String,String>,Folder>) { locations = locations + previous }
    fun newDraft(message: Message? = null, forward: Boolean = false) {
        val account = message?.accountId ?: demoAccounts.first { it.id in selected }.id
        draft = DemoDraft(account = account,
            to = if (message != null && !forward) message.sender.lowercase().replace(" ",".")+"@example.invalid" else "",
            subject = message?.let { (if(forward) "Fwd: " else "Re: ") + it.subject } ?: "",
            body = if (message != null && forward) "\n\n---------- Forwarded message ----------\nFrom: ${message.sender}\nSubject: ${message.subject}\n\n${message.body}" else "")
        opened = null
    }
    fun saveDraft() {
        draft?.let { d -> drafts = drafts.filterNot { it.id == d.id }; if(d.hasContent()) drafts = drafts + d }
        draft = null
    }
    fun discardDraft() { draft?.let { d -> drafts = drafts.filterNot { it.id == d.id } }; draft = null }
    fun simulateSend() {
        val d = draft ?: return
        require(d.account in selected && d.validRecipients())
        sent = sent + d
        discardDraft()
    }
}

@Composable private fun Mailvori(state: MailvoriState, openLive: () -> Unit): Unit = with(state) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val current = messages.find { it.key == opened && it.accountId in selected }
    fun notify(text: String) { scope.launch { snack.showSnackbar(text) } }
    fun moveWithUndo(keys: Set<Pair<String,String>>, destination: Folder) {
        snack.currentSnackbarData?.dismiss()
        val previous = move(keys,destination)
        scope.launch {
            if (snack.showSnackbar("Moved to ${destination.title}", actionLabel="Undo", duration=SnackbarDuration.Short) == SnackbarResult.ActionPerformed) undoMove(previous)
        }
    }
    fun go(destination: Folder, label: String? = null) {
        navigate(destination,label); scope.launch { drawer.close() }
    }
    BackHandler(enabled = drawer.isOpen || panel.isNotEmpty() || current != null || draft != null || sentOpened != null || checked.isNotEmpty()) {
        when {
            panel.isNotEmpty() -> panel = ""
            drawer.isOpen -> scope.launch { drawer.close() }
            draft != null -> saveDraft()
            current != null -> opened = null
            sentOpened != null -> sentOpened = null
            else -> checked = emptySet()
        }
    }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = current == null && draft == null && sentOpened == null,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(310.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer) { Box(Modifier.size(44.dp),contentAlignment=Alignment.Center) { MailGlyph("inbox", tint=MaterialTheme.colorScheme.onPrimaryContainer) } }
                        Spacer(Modifier.width(12.dp)); Column { Text("Mailvori",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold); Text("Demo mailbox",style=MaterialTheme.typography.bodySmall) }
                    }
                    NavigationDrawerItem(label={Text("All accounts")},selected=selected==all,icon={MailGlyph("accounts")},onClick={selected=all;go(Folder.Inbox)})
                    NavigationDrawerItem(label={Text("Add account")},selected=false,icon={MailGlyph("add")},onClick={scope.launch { drawer.close(); openLive() }})
                    HorizontalDivider(Modifier.padding(vertical=8.dp))
                    Folder.entries.forEach { f ->
                        val count = when(f) {
                            Folder.Inbox -> messages.count{it.accountId in selected && it.unread && location(it.key)==Folder.Inbox}
                            Folder.Drafts -> drafts.count { it.account in selected }
                            else -> 0
                        }
                        NavigationDrawerItem(modifier=Modifier.semanticsFor("Open ${f.title} folder"),label={Text(f.title)},selected=folder==f && category==null,icon={MailGlyph(f.icon)},badge={if(count>0)Text(count.toString())},onClick={go(f)})
                    }
                    HorizontalDivider(Modifier.padding(vertical=8.dp))
                    Text("Accounts",Modifier.padding(12.dp),style=MaterialTheme.typography.labelLarge)
                    demoAccounts.forEach { a ->
                        NavigationDrawerItem(label={Column{Text(a.provider);Text(a.address,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}},selected=selected==setOf(a.id),icon={Avatar(a.provider,a.id,32)},onClick={selected=setOf(a.id);go(Folder.Inbox)})
                    }
                    NavigationDrawerItem(label={Text("Manage accounts")},selected=false,icon={MailGlyph("accounts")},onClick={pending=selected;panel="accounts";scope.launch{drawer.close()}})
                    HorizontalDivider(Modifier.padding(vertical=8.dp))
                    Text("Categories",Modifier.padding(12.dp),style=MaterialTheme.typography.labelLarge)
                    categories.forEach { c -> NavigationDrawerItem(label={Text(c)},selected=folder==Folder.Inbox&&category==c,icon={MailGlyph("tag")},onClick={go(Folder.Inbox,c)}) }
                    NavigationDrawerItem(label={Text("Create category")},selected=false,icon={MailGlyph("add")},onClick={panel="categories";scope.launch{drawer.close()}})
                    HorizontalDivider(Modifier.padding(vertical=8.dp))
                    NavigationDrawerItem(label={Text("Settings")},selected=false,icon={MailGlyph("settings")},onClick={panel="settings";scope.launch{drawer.close()}})
                }
            }
        }
    ) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            when {
                draft != null -> Composer(draft!!, selected, { draft=it }, { saveDraft(); notify("Draft kept for this session") }, { panel="discard" }, { panel="send" })
                current != null -> MessageReader(current,
                    onBack={opened=null}, onStar={toggleStar(current.key)},
                    onArchive={moveWithUndo(setOf(current.key),Folder.Archive)},
                    onTrash={moveKeys=setOf(current.key);panel="trash"},
                    onUnread={markRead(current.key,!current.unread); opened=null; notify("Message updated")},
                    onRestore={moveWithUndo(setOf(current.key),Folder.Inbox)},
                    archived=location(current.key)!=Folder.Inbox,
                    onReply={newDraft(current)},onForward={newDraft(current,true)})
                sentOpened != null -> {
                    val d=sentOpened!!
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically){MailAction("back","Back"){sentOpened=null};Text("Sent (demo)",style=MaterialTheme.typography.titleLarge)}
                        Text(d.subject.ifBlank{"(No subject)"},style=MaterialTheme.typography.headlineSmall,modifier=Modifier.padding(vertical=16.dp))
                        Text("From: "+demoAccounts.first{it.id==d.account}.address)
                        Text("To: "+d.to); if(d.cc.isNotBlank())Text("Cc: "+d.cc); if(d.bcc.isNotBlank())Text("Bcc: "+d.bcc)
                        HorizontalDivider(Modifier.padding(vertical=12.dp))
                        Text(d.body,Modifier.verticalScroll(rememberScrollState()))
                        Text("Demo only — no email was transmitted.",style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(top=16.dp))
                    }
                }
                else -> {
                    val visible=visible()
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                            if(checked.isNotEmpty()) {
                                MailAction("close","Clear selection"){checked=emptySet()}
                                Text("${checked.size} selected",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                MailAction("archive","Archive selected"){moveWithUndo(checked,Folder.Archive)}
                                MailAction("mail","Mark selected unread"){checked.forEach{markRead(it,true)};checked=emptySet()}
                                MailAction("trash","Move selected to trash"){moveKeys=checked;panel="trash"}
                            } else {
                                MailAction("menu","Menu"){scope.launch{drawer.open()}}
                                Column(Modifier.weight(1f)) {
                                    Text(folder.title,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                                    Text("Demo",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                                }
                                TextButton(onClick={pending=selected;panel="accounts"}) {
                                    Text(when{selected==all->"All accounts";selected.size==1->"1 account";else->"${selected.size} accounts"},maxLines=1)
                                    Spacer(Modifier.width(4.dp)); MailGlyph("chevron")
                                }
                                MailAction("refresh","Refresh"){notify("Demo mailbox is up to date. Add an account to receive real mail.")}
                            }
                        }
                        OutlinedTextField(search,{search=it;checked=emptySet()},modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),
                            shape=RoundedCornerShape(24.dp),singleLine=true,placeholder={Text("Search mail")},
                            leadingIcon={MailGlyph("search")},trailingIcon={if(search.isNotEmpty())MailAction("close","Clear search"){search=""} else MailAction("filter","Filter and sort"){panel="filters"}})
                        if(folder==Folder.Inbox) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected=category==null,onClick={category=null;checked=emptySet()},label={Text("All mail")})
                            categories.forEach{c->FilterChip(selected=category==c,onClick={category=c;checked=emptySet()},label={Text(c)})}
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(if(folder==Folder.Drafts||folder==Folder.Sent) "This session" else "${visible.size} messages",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            if(folder!=Folder.Drafts&&folder!=Folder.Sent) TextButton(onClick={panel="filters"},contentPadding=PaddingValues(0.dp)){Text(if(filter==Filter.All) sort.name else "${filter.name} · ${sort.name}")}
                        }
                        HorizontalDivider()
                        when(folder) {
                            Folder.Drafts,Folder.Sent -> {
                                val list=(if(folder==Folder.Drafts)drafts else sent).asReversed().filter{d->d.account in selected && (search.isBlank()||listOf(d.to,d.subject,d.body).any{it.contains(search,true)})}
                                if(list.isEmpty()) EmptyMailbox(if(folder==Folder.Drafts)"No drafts" else "No sent messages",Modifier.weight(1f))
                                else LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(bottom=96.dp)){items(list,key={it.id}){d->
                                    Row(Modifier.fillMaxWidth().clickable { if(folder==Folder.Drafts)draft=d else sentOpened=d }.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                                        Avatar(d.to.ifBlank{"Draft"},d.account);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){
                                            Text(d.to.ifBlank{"No recipient"},fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                            Text(d.subject.ifBlank{"(No subject)"},maxLines=1,overflow=TextOverflow.Ellipsis)
                                            Text(d.body,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        }
                                    };HorizontalDivider(Modifier.padding(start=72.dp))
                                }}
                            }
                            else -> if(visible.isEmpty()) EmptyMailbox("No matching messages",Modifier.weight(1f))
                            else LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(bottom=96.dp)) {
                                items(visible,key={"${it.accountId}:${it.id}"}) { m ->
                                    MailRow(m, m.key in checked, onSelect={checked=if(m.key in checked)checked-m.key else checked+m.key},
                                        onOpen={if(checked.isNotEmpty())checked=if(m.key in checked)checked-m.key else checked+m.key else {markRead(m.key); opened=m.key}},
                                        onStar={toggleStar(m.key)})
                                    HorizontalDivider(Modifier.padding(start=72.dp))
                                }
                            }
                        }
                    }
                    ExtendedFloatingActionButton(onClick={newDraft()},modifier=Modifier.align(Alignment.BottomEnd).padding(20.dp),
                        icon={MailGlyph("edit",tint=MaterialTheme.colorScheme.onPrimaryContainer)},text={Text("Compose")})
                }
            }
            SnackbarHost(snack,Modifier.align(Alignment.BottomCenter).padding(bottom=if(draft==null&&current==null)88.dp else 8.dp))
        }
    }
    when(panel) {
        "accounts" -> AlertDialog(onDismissRequest={panel=""},title={Text("View accounts")},text={Column(Modifier.verticalScroll(rememberScrollState())) {
            TextButton(onClick={pending=all}){Text("All accounts")}
            groups.forEach{g->TextButton(enabled=g.members.isNotEmpty(),onClick={pending=g.members}){Text("${g.name} (${g.members.size})")}}
            demoAccounts.forEach{a->Row(verticalAlignment=Alignment.CenterVertically){
                Checkbox(checked=a.id in pending,onCheckedChange={pending=if(it)pending+a.id else pending-a.id},modifier=Modifier.semanticsFor("Include ${a.address}"))
                Text(a.address)
            }}
            OutlinedTextField(groupName,{groupName=it},label={Text("Group name")},singleLine=true)
            TextButton(enabled=groupName.isNotBlank()&&pending.isNotEmpty(),onClick={val n=groupName.trim();groups=groups.filterNot{it.name.equals(n,true)}+AccountGroup(n,pending);groupName=""}){Text("Save selection as group")}
            TextButton(onClick={panel="";openLive()}){Text("Add account")}
        }},confirmButton={TextButton(enabled=pending.isNotEmpty(),onClick={selected=pending;checked=emptySet();panel=""}){Text("Apply")}},dismissButton={TextButton(onClick={panel=""}){Text("Cancel")}})
        "filters" -> AlertDialog(onDismissRequest={panel=""},title={Text("Filter and sort")},text={Column(Modifier.verticalScroll(rememberScrollState())){
            Filter.entries.forEach{f->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(filter==f,{filter=f;checked=emptySet()});Text(f.name)}}
            HorizontalDivider()
            Sort.entries.forEach{s->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(sort==s,{sort=s});Text(s.name)}}
        }},confirmButton={TextButton(onClick={panel=""}){Text("Done")}})
        "categories" -> AlertDialog(onDismissRequest={panel=""},title={Text("Create category")},text={OutlinedTextField(categoryName,{categoryName=it.take(60)},label={Text("Category name")},singleLine=true)},confirmButton={TextButton(enabled=categoryName.isNotBlank()&&categories.none{it.equals(categoryName.trim(),true)},onClick={val c=categoryName.trim();categories=categories+c;categoryName="";navigate(Folder.Inbox,c);panel=""}){Text("Create")}},dismissButton={TextButton(onClick={panel=""}){Text("Cancel")}})
        "settings" -> AlertDialog(onDismissRequest={panel=""},title={Text("Appearance")},text={Column{
            Text("Theme")
            listOf("System","Light","Dark").forEach{mode->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(appearance==mode,{appearance=mode});Text(mode)}}
            Text("Demo changes are kept only for this session. No real mailbox data is stored.",style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton(onClick={panel=""}){Text("Done")}})
        "trash" -> AlertDialog(onDismissRequest={panel=""},title={Text("Move to Trash?")},text={Text("Move ${moveKeys.size} demo message(s) to Trash. You can restore them.")},confirmButton={TextButton(onClick={panel="";moveWithUndo(moveKeys,Folder.Trash)}){Text("Move to Trash")}},dismissButton={TextButton(onClick={panel=""}){Text("Cancel")}})
        "discard" -> AlertDialog(onDismissRequest={panel=""},title={Text("Discard draft?")},text={Text("The current demo draft will be removed.")},confirmButton={TextButton(onClick={discardDraft();panel=""}){Text("Discard")}},dismissButton={TextButton(onClick={panel=""}){Text("Keep editing")}})
        "send" -> AlertDialog(onDismissRequest={panel=""},title={Text("Send demo message?")},text={Text("This will move your draft to the demo Sent folder. No email will be transmitted.")},confirmButton={TextButton(onClick={simulateSend();panel="";navigate(Folder.Sent);notify("Demo message saved to Sent. No email transmitted.")}){Text("Send demo")}},dismissButton={TextButton(onClick={panel=""}){Text("Cancel")}})
    }
}

@Composable private fun EmptyMailbox(text: String, modifier: Modifier) {
    Column(modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surfaceVariant){Box(Modifier.size(76.dp),contentAlignment=Alignment.Center){MailGlyph("inbox",size=32)}}
        Text(text,Modifier.padding(16.dp),style=MaterialTheme.typography.titleMedium)
    }
}

@Composable private fun Avatar(name: String, account: String, diameter: Int = 44, chosen: Boolean = false) {
    val color=when(account){"a"->Color(0xFFD6E9D6);"b"->Color(0xFFDCE5F5);else->Color(0xFFF4E1C8)}
    Surface(shape=CircleShape,color=if(chosen)MaterialTheme.colorScheme.primary else color,modifier=Modifier.size(diameter.dp)) {
        Box(contentAlignment=Alignment.Center) {
            if(chosen) MailGlyph("check",tint=MaterialTheme.colorScheme.onPrimary)
            else Text(name.trim().split(" ").filter{it.isNotEmpty()}.take(2).joinToString(""){it.take(1).uppercase()}.ifBlank{"?"},color=Color(0xFF203D3A),style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.SemiBold)
        }
    }
}
@Composable private fun MailRow(m: Message, chosen:Boolean,onSelect:()->Unit,onOpen:()->Unit,onStar:()->Unit) {
    val account=demoAccounts.first{it.id==m.accountId}
    Row(Modifier.fillMaxWidth().background(if(chosen)MaterialTheme.colorScheme.primaryContainer else if(m.unread)MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.35f) else MaterialTheme.colorScheme.surface).padding(start=12.dp,end=4.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.Top) {
        Box(Modifier.size(48.dp).clickable(onClick=onSelect).semanticsFor("Select ${m.subject}"),contentAlignment=Alignment.Center){Avatar(m.sender,m.accountId,44,chosen)}
        Column(Modifier.weight(1f).clickable(onClick=onOpen).semanticsFor("Open message: ${m.subject}").padding(horizontal=8.dp,vertical=2.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(m.sender,Modifier.weight(1f),fontWeight=if(m.unread)FontWeight.Bold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                if(m.unread)Box(Modifier.padding(start=4.dp).size(7.dp).background(MaterialTheme.colorScheme.primary,CircleShape))
                Spacer(Modifier.width(6.dp));Text(if(m.received>=11)"Today" else "Yesterday",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(m.subject,fontWeight=if(m.unread)FontWeight.SemiBold else FontWeight.Normal,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
            Text(m.body,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=3.dp)){
                Text(account.provider,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                if(m.attachment){Spacer(Modifier.width(8.dp));MailGlyph("clip",size=14);Text(" Attachment",style=MaterialTheme.typography.labelSmall)}
            }
        }
        MailAction("star",if(m.starred)"Unstar" else "Star",tint=if(m.starred)Color(0xFFB98A22) else MaterialTheme.colorScheme.onSurfaceVariant,filled=m.starred,onClick=onStar)
    }
}

@Composable private fun MessageReader(m:Message,onBack:()->Unit,onStar:()->Unit,onArchive:()->Unit,onTrash:()->Unit,onUnread:()->Unit,onRestore:()->Unit,archived:Boolean,onReply:()->Unit,onForward:()->Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
            MailAction("back","Back",onClick=onBack); Spacer(Modifier.weight(1f))
            if(archived)MailAction("inbox","Restore to Inbox",onClick=onRestore) else MailAction("archive","Archive",onClick=onArchive)
            MailAction("trash","Move to trash",onClick=onTrash)
            MailAction("mail",if(m.unread)"Mark read" else "Mark unread",onClick=onUnread)
            MailAction("star",if(m.starred)"Unstar" else "Star",tint=if(m.starred)Color(0xFFB98A22) else MaterialTheme.colorScheme.onSurfaceVariant,filled=m.starred,onClick=onStar)
        }
        HorizontalDivider()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(m.subject,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
            Text(demoAccounts.first{it.id==m.accountId}.provider+" · Demo",Modifier.padding(top=6.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Avatar(m.sender,m.accountId);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)) {
                    Text(m.sender,fontWeight=FontWeight.SemiBold)
                    Text("to "+demoAccounts.first{it.id==m.accountId}.address,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if(m.received>=11)"Today" else "Yesterday",style=MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider(Modifier.padding(vertical=20.dp))
            Text(m.body,style=MaterialTheme.typography.bodyLarge)
            if(m.attachment) {
                Spacer(Modifier.height(24.dp))
                Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){MailGlyph("clip");Spacer(Modifier.width(12.dp));Text("Sample attachment\nNo file available in demo",style=MaterialTheme.typography.bodySmall)}
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick=onReply,modifier=Modifier.weight(1f)){MailGlyph("reply");Spacer(Modifier.width(8.dp));Text("Reply")}
            OutlinedButton(onClick=onForward,modifier=Modifier.weight(1f)){MailGlyph("forward");Spacer(Modifier.width(8.dp));Text("Forward")}
        }
    }
}

@Composable private fun Composer(d: DemoDraft, allowedAccounts:Set<String>,onChange:(DemoDraft)->Unit,onBack:()->Unit,onDiscard:()->Unit,onSend:()->Unit) {
    var accountsOpen by remember{mutableStateOf(false)}
    var showCopies by remember{mutableStateOf(d.cc.isNotBlank()||d.bcc.isNotBlank())}
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
            MailAction("back","Back",onClick=onBack)
            Text("New message",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
            MailAction("trash","Discard draft",onClick=onDiscard)
            IconButton(onClick=onSend,enabled=d.validRecipients(),modifier=Modifier.semanticsFor("Send")){MailGlyph("send",tint=if(d.validRecipients())MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.45f))}
        }
        HorizontalDivider()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){
                Text("From",Modifier.width(54.dp),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.weight(1f)){
                    TextButton(onClick={accountsOpen=true},contentPadding=PaddingValues(4.dp)){Text(demoAccounts.first{it.id==d.account}.address,maxLines=1,overflow=TextOverflow.Ellipsis);MailGlyph("chevron")}
                    DropdownMenu(expanded=accountsOpen,onDismissRequest={accountsOpen=false}){demoAccounts.filter{it.id in allowedAccounts}.forEach{a->DropdownMenuItem(text={Text(a.address)},onClick={onChange(d.copy(account=a.id));accountsOpen=false})}}
                }
            }
            HorizontalDivider()
            Row(verticalAlignment=Alignment.CenterVertically){
                ComposeField("To",d.to,{onChange(d.copy(to=it))},Modifier.weight(1f),email=true)
                TextButton(onClick={showCopies=!showCopies}){Text("Cc/Bcc")}
            }
            HorizontalDivider()
            if(showCopies){ComposeField("Cc",d.cc,{onChange(d.copy(cc=it))},email=true);HorizontalDivider();ComposeField("Bcc",d.bcc,{onChange(d.copy(bcc=it))},email=true);HorizontalDivider()}
            ComposeField("Subject",d.subject,{onChange(d.copy(subject=it))});HorizontalDivider()
            TextField(d.body,{onChange(d.copy(body=it))},modifier=Modifier.fillMaxWidth().heightIn(min=160.dp),placeholder={Text("Write your message…")},colors=mailFieldColors())
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("Demo only · no email transmitted",Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick=onBack){Text("Save draft")}
        }
    }
}

@Composable private fun ComposeField(label:String,value:String,change:(String)->Unit,modifier:Modifier=Modifier,email:Boolean=false){
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.width(64.dp),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
        TextField(value,change,modifier=Modifier.weight(1f).semanticsFor(label),singleLine=true,colors=mailFieldColors(),keyboardOptions=KeyboardOptions(keyboardType=if(email)KeyboardType.Email else KeyboardType.Text))
    }
}
@Composable internal fun mailFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
    focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent
)
