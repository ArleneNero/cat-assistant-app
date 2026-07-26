package com.example.ui.chat

enum class InteractionRoute { INPUT, ASK }

/** Pure routing seam. UI state and coroutine ownership remain in ChatViewModel. */
class InteractionRouter {
    fun route(context: RequestContext): InteractionRoute = when (context.mode) {
        InteractionMode.INPUT -> InteractionRoute.INPUT
        InteractionMode.ASK -> InteractionRoute.ASK
    }

    fun targetRole(activeRole: DomainRole, mentionedRole: DomainRole?): DomainRole =
        mentionedRole ?: activeRole
}
