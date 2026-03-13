package dev.minios.ocremote.ui.screens.chat

import dev.minios.ocremote.domain.model.Message
import dev.minios.ocremote.domain.model.Part
import dev.minios.ocremote.domain.model.Session
import dev.minios.ocremote.domain.model.TimeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionDerivedStateTest {

    @Test
    fun `orders messages filters reverted content and attaches parts`() {
        val session = session(revert = Session.Revert(messageId = "m3"))
        val messages = listOf(
            assistantMessage(id = "m3", created = 30),
            userMessage(id = "m2", created = 20, agent = "build"),
            assistantMessage(id = "m1", created = 10)
        )
        val parts = mapOf(
            "m1" to listOf(textPart(messageId = "m1", text = "first")),
            "m2" to listOf(textPart(messageId = "m2", text = "second")),
            "m3" to listOf(textPart(messageId = "m3", text = "third"))
        )

        val state = buildSessionDerivedState(
            session = session,
            sessionMessages = messages,
            allParts = parts,
            loading = false
        )

        assertEquals(listOf("m1", "m2"), state.chatMessages.map { it.message.id })
        assertEquals(listOf("first", "second"), state.chatMessages.map { (it.parts.single() as Part.Text).text })
        assertEquals(session.revert, state.revert)
    }

    @Test
    fun `suppresses partial sse-only history while initial load is still pending`() {
        val state = buildSessionDerivedState(
            session = session(),
            sessionMessages = listOf(
                assistantMessage(id = "m1", created = 10),
                assistantMessage(id = "m2", created = 20)
            ),
            allParts = emptyMap(),
            loading = true
        )

        assertTrue(state.chatMessages.isEmpty())
    }

    @Test
    fun `keeps partial history visible once a user message exists`() {
        val state = buildSessionDerivedState(
            session = session(),
            sessionMessages = listOf(
                assistantMessage(id = "m1", created = 10),
                userMessage(id = "m2", created = 20)
            ),
            allParts = emptyMap(),
            loading = true
        )

        assertEquals(listOf("m1", "m2"), state.chatMessages.map { it.message.id })
    }

    @Test
    fun `suppresses repeated patch cards in derived chat messages`() {
        val messages = listOf(
            assistantMessage(id = "m1", created = 10),
            assistantMessage(id = "m2", created = 20)
        )
        val parts = mapOf(
            "m1" to listOf(patchPart(messageId = "m1", hash = "same-hash")),
            "m2" to listOf(patchPart(messageId = "m2", hash = "same-hash"))
        )

        val state = buildSessionDerivedState(
            session = session(),
            sessionMessages = messages,
            allParts = parts,
            loading = false
        )

        assertEquals(1, state.chatMessages[0].parts.size)
        assertTrue(state.chatMessages[0].parts[0] is Part.Patch)
        assertTrue(state.chatMessages[1].parts.isEmpty())
    }

    @Test
    fun `tracks last user selections and assistant totals`() {
        val modelA = Message.User.Model(providerId = "openai", modelId = "gpt-4o")
        val modelB = Message.User.Model(providerId = "anthropic", modelId = "claude-3-7")
        val messages = listOf(
            userMessage(id = "m1", created = 10, agent = "build", model = modelA),
            assistantMessage(
                id = "m2",
                created = 20,
                cost = 0.25,
                tokens = Message.Assistant.Tokens(input = 100, output = 0, reasoning = 5)
            ),
            userMessage(id = "m3", created = 30, agent = "plan", model = modelB),
            assistantMessage(
                id = "m4",
                created = 40,
                cost = 0.75,
                tokens = Message.Assistant.Tokens(
                    input = 200,
                    output = 50,
                    reasoning = 10,
                    cache = Message.Assistant.Tokens.Cache(read = 3, write = 2)
                )
            )
        )

        val state = buildSessionDerivedState(
            session = session(),
            sessionMessages = messages,
            allParts = emptyMap(),
            loading = false
        )

        assertEquals(modelB, state.lastUserModel)
        assertEquals("plan", state.lastUserAgent)
        assertEquals(1.0, state.totalCost, 0.0)
        assertEquals(300, state.totalInputTokens)
        assertEquals(50, state.totalOutputTokens)
        assertEquals(265, state.lastContextTokens)
    }

    private fun session(revert: Session.Revert? = null) = Session(
        id = SESSION_ID,
        directory = "/tmp/project",
        title = "Test Session",
        version = "1",
        time = Session.Time(created = 1, updated = 1),
        revert = revert
    )

    private fun userMessage(
        id: String,
        created: Long,
        agent: String? = null,
        model: Message.User.Model? = null
    ) = Message.User(
        id = id,
        sessionId = SESSION_ID,
        time = TimeInfo(created = created),
        agent = agent,
        model = model
    )

    private fun assistantMessage(
        id: String,
        created: Long,
        cost: Double? = null,
        tokens: Message.Assistant.Tokens? = null
    ) = Message.Assistant(
        id = id,
        sessionId = SESSION_ID,
        time = TimeInfo(created = created),
        parentId = "parent-$id",
        cost = cost,
        tokens = tokens
    )

    private fun textPart(messageId: String, text: String) = Part.Text(
        id = "part-$messageId",
        sessionId = SESSION_ID,
        messageId = messageId,
        text = text
    )

    private fun patchPart(messageId: String, hash: String) = Part.Patch(
        id = "patch-$messageId",
        sessionId = SESSION_ID,
        messageId = messageId,
        hash = hash,
        files = listOf("file.txt")
    )

    private companion object {
        const val SESSION_ID = "session-1"
    }
}
