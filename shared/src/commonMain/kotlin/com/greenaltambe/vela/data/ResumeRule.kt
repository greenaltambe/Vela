package com.greenaltambe.vela.data

/** When a watched video counts as unfinished. Continue watching and resuming use the same rule, so a card on the shelf always resumes. */
object ResumeRule {
    /** A video left before this is "not started". */
    const val MIN_MS = 5_000L

    /** This close to the end is finished, whatever the length. */
    const val END_SLACK_MS = 10_000L

    /** Past [FINISHED_PERCENT] percent a video is finished once no more than this is left; a long video with more left is not. */
    const val NEAR_END_MS = 180_000L
    const val FINISHED_PERCENT = 90

    /** Videos this short (the longest a Short can be) stay off the shelf: the history does not record which videos were Shorts. */
    const val SHELF_ABOVE_DURATION_MS = 180_000L

    /** Whether opening the video again starts at [positionMs]. [durationMs] 0 means unknown: only the start counts. */
    fun resumes(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs < MIN_MS) return false
        if (durationMs <= 0) return true
        val left = durationMs - positionMs
        return left > END_SLACK_MS && !(positionMs * 100 >= durationMs * FINISHED_PERCENT && left <= NEAR_END_MS)
    }

    /** Whether Continue watching offers it. */
    fun onShelf(positionMs: Long, durationMs: Long): Boolean =
        resumes(positionMs, durationMs) && (durationMs <= 0 || durationMs > SHELF_ABOVE_DURATION_MS)
}
