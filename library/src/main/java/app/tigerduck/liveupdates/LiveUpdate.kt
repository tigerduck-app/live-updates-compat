package app.tigerduck.liveupdates

import android.app.PendingIntent
import androidx.annotation.ColorInt
import androidx.core.app.NotificationCompat
import java.util.Locale

/**
 * One Live Update, as the app describes it. [LiveUpdates.post] turns it into what this phone's
 * skin needs.
 *
 * Every time is wall-clock milliseconds (`System.currentTimeMillis()`), the clock the system's
 * chronometer and alarms run on.
 *
 * Before 1.0, a new version may add properties here, which changes the constructor; rebuild
 * against it.
 */
public data class LiveUpdate(
    /** The notification id. Post again with the same id to update it. */
    public val id: Int,
    /** A channel the app has already created. */
    public val channelId: String,
    public val title: CharSequence,
    /** The status line under the title. */
    public val text: CharSequence? = null,
    /**
     * Lines for the expanded view: big text on most skins, and the sub text on ColorOS's Live
     * Alerts card, which shows only the countdown where [text] would go while one runs.
     */
    public val details: List<CharSequence> = emptyList(),
    /** When the countdown ends; null for none. A time already past shows no countdown. */
    public val countdownTo: Long? = null,
    /** A bar from 0 to 1; null for none. Nothing moves it between posts. */
    public val progress: Float? = null,
    /**
     * The bar's colors, as even segments in order. Only ColorOS's card draws them (it reads only
     * `ProgressStyle`); elsewhere the bar takes the notification's color.
     */
    public val progressColors: List<Int> = emptyList(),
    /** The one line vivo's SuperX card shows under its countdown; [text] and [title] by default. */
    public val summary: CharSequence? = null,
    public val tapIntent: PendingIntent? = null,
    public val icon: LiveUpdateIcon,
    @param:ColorInt @get:ColorInt public val color: Int? = null,
    /**
     * Whether this post may sound and pop up. The previous post is taken down first, so the
     * system alerts again; a post that only updates the same Live Update leaves this false.
     */
    public val alert: Boolean = false,
    /**
     * Whether [countdownTo] is real time. False only for a preview on a held debug clock, whose
     * end never comes: then the system does not take the post down soon after its end, vivo's
     * island is not handed it to run as its own countdown, and where a skin shows the minutes as
     * text, they are not redrawn.
     *
     * In real time, the system takes the post down soon after its end by itself, in case the
     * app's own update never comes: some skins freeze a backgrounded app and delete or delay its
     * alarms, and a chronometer left up counts into negative time.
     */
    public val realTime: Boolean = true,
    /** The language the minutes are written in where a skin needs them as text; the phone's by default. */
    public val locale: Locale? = null,
    /** Runs last, on the builder the library made, for anything the app sets itself. */
    public val customize: ((NotificationCompat.Builder) -> Unit)? = null,
)
