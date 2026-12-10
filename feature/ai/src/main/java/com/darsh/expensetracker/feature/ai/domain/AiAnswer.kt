package com.darsh.expensetracker.feature.ai.domain

/** Why the AI didn't answer (spec 8.6). Each has one friendly message. */
enum class AiFailure(val message: String) {
    OFFLINE("You're offline. Try again when you're connected."),
    NOT_SIGNED_IN("AI needs cloud sign-in. Sign in under Settings > Cloud sync."),
    NOT_IN_BUILD("AI isn't available in this build."),
    NOT_SET_UP("AI isn't set up yet."),
    LIMIT("The free AI limit is used up for now. Try again in a few hours."),
    FAILED("The AI didn't answer. Try again in a minute."),
    ;

    companion object {
        /** The cloud function's reason (supabase/functions/ai/logic.ts) as a failure. */
        fun fromCloud(code: Int, error: String?): AiFailure = when (error) {
            "not_signed_in" -> NOT_SIGNED_IN
            "not_set_up" -> NOT_SET_UP
            "limit" -> LIMIT
            else -> when (code) {
                401 -> NOT_SIGNED_IN
                404 -> NOT_SET_UP // the function isn't deployed yet
                429 -> LIMIT
                else -> FAILED
            }
        }
    }
}

/** An answer, and which AI wrote it, or why there is none. */
sealed interface AiResult {
    data class Answer(val text: String, val model: String) : AiResult
    data class Failed(val failure: AiFailure) : AiResult
}

/** A message in a chat, for the AI's context (spec 8.5). */
data class AiTurn(val fromUser: Boolean, val text: String)
