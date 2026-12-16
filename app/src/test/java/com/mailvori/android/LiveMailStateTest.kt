package com.mailvori.android

import com.mailvori.model.DeliveryOutcome
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Test

class LiveMailStateTest {
    private class QueuedIo : CoroutineDispatcher() {
        private val pending = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { pending.addLast(block) }
        fun runPending() { while (pending.isNotEmpty()) pending.removeFirst().run() }
    }

    @Test fun pendingAndAcceptedOutcomeRetainedByStateOwner() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val io = QueuedIo()
        try {
            val state = LiveMailState(scope, io)
            state.open(); state.composing = true; state.body = "disposable fixture"
            var submissions = 0
            state.perform("fixture", true, { submissions++; DeliveryOutcome.Accepted }, state::recordSubmission)
            assertTrue(state.busy)
            state.close()
            assertTrue(state.isOpen)
            state.perform("fixture", true, { submissions++; DeliveryOutcome.Accepted }, state::recordSubmission)
            io.runPending()
            assertEquals(1, submissions)
            assertFalse(state.busy)
            assertFalse(state.composing)
            assertEquals("", state.body)
            assertTrue(state.status.contains("server accepted"))
        } finally { scope.cancel() }
    }

    @Test fun uncertainOutcomeSurvivesLeavingAndBlocksResubmission() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val io = QueuedIo()
        try {
            val state = LiveMailState(scope, io)
            state.open(); state.composing = true; state.body = "disposable fixture"
            var submissions = 0
            state.perform("fixture", true, { submissions++; DeliveryOutcome.Uncertain }, state::recordSubmission)
            io.runPending()
            assertTrue(state.uncertain)
            assertEquals("disposable fixture", state.body)
            state.close(); state.open()
            assertTrue(state.uncertain)
            state.perform("fixture", true, { submissions++; DeliveryOutcome.Accepted }, state::recordSubmission)
            io.runPending()
            assertEquals(1, submissions)
            assertTrue(state.status.contains("uncertain"))
        } finally { scope.cancel() }
    }

    @Test fun unexpectedSubmissionFailureIsUncertain() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val io = QueuedIo()
        try {
            val state = LiveMailState(scope, io)
            state.perform<DeliveryOutcome>("fixture", true, { error("fixture failure") }, state::recordSubmission)
            io.runPending()
            assertFalse(state.busy)
            assertTrue(state.uncertain)
        } finally { scope.cancel() }
    }
}
