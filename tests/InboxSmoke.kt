import com.mailvori.model.*
fun main() {
    val a = Message("a","1","Zed","Interview","Hello",3,setOf("Primary","Jobs"))
    val b = Message("b","1","Amy","Receipt","Hello",2,setOf("Finance"),starred=true)
    val c = Message("c","1","Ben","News","Hello",1,setOf("Primary"),unread=false,attachment=true)
    val all=listOf(a,b,c)
    val q=InboxQuery(setOf("a","b","c"),null)
    check(selectMessages(all,q.copy(accounts=setOf("a","c")))==listOf(a,c))
    check(selectMessages(all,q.copy(accounts=emptySet())).isEmpty())
    check(selectMessages(all,q.copy(category="Jobs"))==listOf(a))
    check(selectMessages(all,q.copy(search="RECEIPT"))==listOf(b))
    check(selectMessages(all,q.copy(filter=Filter.Unread))==listOf(a,b))
    check(selectMessages(all,q.copy(filter=Filter.Starred))==listOf(b))
    check(selectMessages(all,q.copy(filter=Filter.Attachments))==listOf(c))
    check(selectMessages(all,q.copy(sort=Sort.Oldest))==listOf(c,b,a))
    check(selectMessages(all,q.copy(sort=Sort.Sender))==listOf(b,c,a))
    check(selectMessages(all,q.copy(accounts=setOf("a"),category="Finance")).isEmpty())
    val updated=all.updateMessage(a.key){it.copy(unread=false)}
    check(!updated[0].unread && updated[1]==b && updated[2]==c)
    check(runCatching { all.updateMessage(a.key){it.copy(accountId="b")} }.isFailure)
    println("12 inbox smoke checks passed")
    checkMailboxIsolation()
    checkCredentialEnvelope()
}
