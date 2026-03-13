package dev.minios.ocremote.ui.screens.chat

import dev.minios.ocremote.domain.model.Message
import dev.minios.ocremote.domain.model.Part
import dev.minios.ocremote.domain.model.Session

internal data class SessionDerivedState(
    val sessionTitle: String = "Chat",
    val shareUrl: String? = null,
    val revert: Session.Revert? = null,
    val chatMessages: List<ChatMessage> = emptyList(),
    val lastUserModel: Message.User.Model? = null,
    val lastUserAgent: String? = null,
    val totalCost: Double = 0.0,
    val totalInputTokens: Int = 0,
    val totalOutputTokens: Int = 0,
    val lastContextTokens: Int = 0
)

internal fun buildSessionDerivedState(
    session: Session?,
    sessionMessages: List<Message>,
    allParts: Map<String, List<Part>>,
    loading: Boolean
): SessionDerivedState {
    val orderedMessages = if (sessionMessages.size > 1) {
        sessionMessages.sortedBy { it.time.created }
    } else {
        sessionMessages
    }
    val revert = session?.revert

    var lastUserModel: Message.User.Model? = null
    var lastUserAgent: String? = null
    var totalCost = 0.0
    var totalInputTokens = 0
    var totalOutputTokens = 0
    var lastContextTokens = 0

    for (message in orderedMessages) {
        when (message) {
            is Message.User -> {
                if (message.model != null) {
                    lastUserModel = message.model
                }
                if (message.agent != null) {
                    lastUserAgent = message.agent
                }
            }

            is Message.Assistant -> {
                totalCost += message.cost ?: 0.0
                totalInputTokens += message.tokens?.input ?: 0
                totalOutputTokens += message.tokens?.output ?: 0
                val tokens = message.tokens
                if (tokens != null && tokens.output > 0) {
                    lastContextTokens = tokens.input + tokens.output + tokens.reasoning +
                        tokens.cache.read + tokens.cache.write
                }
            }
        }
    }

    val visibleMessages = if (revert != null) {
        orderedMessages.filter { it.id < revert.messageId }
    } else {
        orderedMessages
    }

    val hasUserMessage = orderedMessages.any { it is Message.User }
    val shouldSuppressPartialData = loading && orderedMessages.size < 3 && !hasUserMessage

    val chatMessages = if (shouldSuppressPartialData) {
        emptyList()
    } else {
        suppressRepeatedPatchCards(visibleMessages.map { message ->
            ChatMessage(
                message = message,
                parts = allParts[message.id].orEmpty()
            )
        })
    }

    return SessionDerivedState(
        sessionTitle = session?.title ?: "Chat",
        shareUrl = session?.share?.url,
        revert = revert,
        chatMessages = chatMessages,
        lastUserModel = lastUserModel,
        lastUserAgent = lastUserAgent,
        totalCost = totalCost,
        totalInputTokens = totalInputTokens,
        totalOutputTokens = totalOutputTokens,
        lastContextTokens = lastContextTokens
    )
}
