package com.mailvori.model

/**
 * A mailbox capability is scoped to one known account. Provider message IDs
 * are local to that account, never globally unique. This synchronous contract
 * is for local snapshots; remote adapters must perform I/O off the UI thread.
 */
interface AccountMailbox {
    val accountId: String
    fun list(): List<Message>
    fun read(messageId: String): Message?
    fun setUnread(messageId: String, unread: Boolean): Message
    fun setStarred(messageId: String, starred: Boolean): Message
}

/** Local mailbox lookup; this is not provider authentication. */
interface MailboxStore {
    fun open(accountId: String): AccountMailbox
}

/**
 * Deterministic, memory-only implementation for the preview and tests.
 * Reject unknown accounts, blank IDs, duplicate IDs within one account,
 * and orphan messages. No network, disk persistence or credentials.
 */
class InMemoryMailboxStore(
    accounts: Collection<Account>,
    messages: Collection<Message>
) : MailboxStore {
    private val lock = Any()
    private val byAccount = LinkedHashMap<String, LinkedHashMap<String, Message>>()

    init {
        accounts.forEach { account ->
            require(account.id.isNotBlank()) { "Blank account ID" }
            require(account.id !in byAccount) { "Duplicate account ID" }
            byAccount[account.id] = LinkedHashMap()
        }
        messages.forEach { message ->
            require(message.id.isNotBlank()) { "Blank message ID" }
            val mailbox = requireNotNull(byAccount[message.accountId]) { "Unknown account" }
            require(message.id !in mailbox) { "Duplicate message ID within account" }
            mailbox[message.id] = snapshot(message)
        }
    }

    private fun snapshot(message: Message): Message =
        message.copy(categories = message.categories.toSet())

    override fun open(accountId: String): AccountMailbox {
        require(accountId.isNotBlank()) { "Blank account ID" }
        val mailbox = synchronized(lock) {
            requireNotNull(byAccount[accountId]) { "Unknown account" }
        }
        return object : AccountMailbox {
            override val accountId: String = accountId

            override fun list(): List<Message> = synchronized(lock) {
                mailbox.values.map { snapshot(it) }
            }

            override fun read(messageId: String): Message? = synchronized(lock) {
                require(messageId.isNotBlank()) { "Blank message ID" }
                mailbox[messageId]?.let { snapshot(it) }
            }

            private fun mutate(messageId: String, transform: (Message) -> Message): Message =
                synchronized(lock) {
                    require(messageId.isNotBlank()) { "Blank message ID" }
                    val old = requireNotNull(mailbox[messageId]) { "Unknown message in account" }
                    val updated = transform(old)
                    check(updated.key == old.key)
                    mailbox[messageId] = updated
                    snapshot(updated)
                }

            override fun setUnread(messageId: String, unread: Boolean): Message =
                mutate(messageId) { it.copy(unread = unread) }

            override fun setStarred(messageId: String, starred: Boolean): Message =
                mutate(messageId) { it.copy(starred = starred) }
        }
    }
}
