package `in`.sarthi.guide

/**
 * Coordinates live voice prompts so an in-progress spoken statement always completes
 * before the next statement begins, coalescing rapid screen updates to the latest prompt.
 */
internal class SpeechTurnQueue {
    var active: String? = null
        private set
    var pending: String? = null
        private set

    val isSpeaking: Boolean
        get() = active != null

    val latestStatement: String?
        get() = pending ?: active

    /**
     * Submits [statement] for playback. Returns the text to play immediately when idle or when
     * [interrupt] is true, or `null` if it was queued behind an active statement or already active.
     */
    fun enqueue(statement: String, interrupt: Boolean = false): String? {
        if (statement.isBlank()) return null
        if (interrupt) {
            active = statement
            pending = null
            return statement
        }
        if (active == null) {
            active = statement
            pending = null
            return statement
        }
        pending = if (statement == active) null else statement
        return null
    }

    /**
     * Marks the active statement completed and promotes the next queued statement, if any.
     */
    fun onFinished(): String? {
        val next = pending
        active = next
        pending = null
        return next
    }

    /** Clears active and pending state on explicit cancellation. */
    fun clear() {
        active = null
        pending = null
    }
}
