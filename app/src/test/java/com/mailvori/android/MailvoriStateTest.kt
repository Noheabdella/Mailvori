package com.mailvori.android

import org.junit.Assert.*
import org.junit.Test

class MailvoriStateTest {
    @Test fun foldersAndUndoRespectAccountScopedKeys() {
        val s=MailvoriState()
        val personal="a" to "1"
        val work="b" to "1"
        val previous=s.move(setOf(personal),Folder.Archive)
        assertFalse(s.visible().any { it.key==personal })
        assertTrue(s.visible().any { it.key==work })
        s.navigate(Folder.Archive)
        assertEquals(listOf(personal),s.visible().map{it.key})
        s.undoMove(previous)
        s.navigate(Folder.Inbox)
        assertTrue(s.visible().any{it.key==personal})
    }
    @Test fun draftsStayAssociatedWithOriginatingAccount() {
        val s=MailvoriState()
        s.selected=setOf("b")
        s.newDraft()
        s.draft=s.draft!!.copy(to="test@example.invalid",subject="Fixture")
        s.saveDraft()
        assertEquals("b",s.drafts.single().account)
        s.draft=s.drafts.single()
        s.simulateSend()
        assertTrue(s.drafts.isEmpty())
        assertEquals("b",s.sent.single().account)
        assertNull(s.draft)
    }
    @Test fun invalidRecipientsAndCrossAccountMovesFailClosed() {
        assertFalse(DemoDraft(account="a",to="invalid").validRecipients())
        assertFalse(DemoDraft(account="a",to="ok@example.invalid",cc="invalid").validRecipients())
        assertTrue(DemoDraft(account="a",to="ok@example.invalid").validRecipients())
        val s=MailvoriState()
        s.selected=setOf("a")
        try { s.move(setOf("b" to "1"),Folder.Trash);fail("Cross-account move succeeded") }
        catch (_:IllegalArgumentException) {}
        assertEquals(Folder.Inbox,s.location("b" to "1"))
    }
}
