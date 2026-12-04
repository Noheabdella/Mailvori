package com.mailvori.model

data class Account(val id: String, val address: String, val provider: String)
data class AccountGroup(val name: String, val members: Set<String>)
data class Message(val accountId: String, val id: String, val sender: String, val subject: String, val body: String, val received: Long, val categories: Set<String>, val unread: Boolean = true, val starred: Boolean = false, val attachment: Boolean = false) {
    val key get() = accountId to id
}
enum class Filter { All, Unread, Starred, Attachments }
enum class Sort { Newest, Oldest, Sender }
data class InboxQuery(val accounts: Set<String>, val category: String? = "Primary", val search: String = "", val filter: Filter = Filter.All, val sort: Sort = Sort.Newest)
fun selectMessages(messages: List<Message>, query: InboxQuery): List<Message> {
    val result = messages.filter { m ->
        m.accountId in query.accounts &&
        (query.category == null || query.category in m.categories) &&
        (query.search.isBlank() || listOf(m.sender,m.subject,m.body).any { it.contains(query.search.trim(), ignoreCase = true) }) &&
        when(query.filter) { Filter.All -> true; Filter.Unread -> m.unread; Filter.Starred -> m.starred; Filter.Attachments -> m.attachment }
    }
    return when(query.sort) {
        Sort.Newest -> result.sortedByDescending { it.received }
        Sort.Oldest -> result.sortedBy { it.received }
        Sort.Sender -> result.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.sender })
    }
}
fun List<Message>.updateMessage(key: Pair<String,String>, transform: (Message) -> Message): List<Message> = map { if(it.key == key) transform(it).also { updated -> require(updated.key == key) } else it }
