package app.tigerduck.liveupdates

/**
 * The least a post counting down is given before the system may take it down, however close to
 * its end it went up: the app's own update for the end is due about then, and a post that
 * expired first would leave the island blank until it came.
 */
internal const val MIN_LIFETIME_MS = 30_000L

/** How long past its end a post counting down stays up, at most, if the app's update never comes. */
internal const val EXPIRY_GRACE_MS = 10_000L

/**
 * The value for `setTimeoutAfter` on a post counting down to [targetMs]: the later of its end and
 * [MIN_LIFETIME_MS] from [nowMs], plus [EXPIRY_GRACE_MS]. Null when the countdown is already over.
 *
 * A safety net. vivo deletes a frozen app's alarms, ColorOS turns exact alarms into windows of up
 * to 90 s, and Honor delivered late, so an app's own update for the end can come long after it.
 */
internal fun expiryTimeoutMs(targetMs: Long, nowMs: Long): Long? {
    if (targetMs <= nowMs) return null
    return maxOf(targetMs - nowMs, MIN_LIFETIME_MS) + EXPIRY_GRACE_MS
}
