package app.tigerduck.liveupdates

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Keeps a static countdown current. Where the island never reads the timer, the minutes are text
 * ([StaticCountdown]), and nothing changes them but a new post. So the library posts again itself
 * each time the minute changes: from an alarm, which starts the process if it has died, and as the
 * screen comes on, while the process is up to hear it.
 *
 * It needs nothing from the app. The post to redraw is read back from the notification manager,
 * where everything it had is still kept, and only the minutes and the timeout change.
 */
internal object Redraw {
    /** The clock and the promotion check the receivers use; tests stand in for them. */
    @Volatile internal var nowMs: () -> Long = System::currentTimeMillis

    @Volatile internal var promoted: (() -> Boolean)? = null

    internal const val EXTRA_COUNTDOWN_TO = "app.tigerduck.liveupdates.countdownTo"
    internal const val EXTRA_LOCALE = "app.tigerduck.liveupdates.locale"
    internal const val EXTRA_TOKEN = "app.tigerduck.liveupdates.token"

    /**
     * Held by [LiveUpdates.post] and [LiveUpdates.cancel] as well as by a redraw, so a redraw
     * never reads a post back, and posts its rebuild, across an app's post or cancel.
     */
    internal val lock = Any()

    /**
     * The token of the last post this process made for each id, or [CANCELLED]. The system
     * takes a post or a cancel in a little after the call returns, so a redraw can still read
     * the post before; one whose token is not the last made here is such a read, and left alone.
     * A new process has made none, and redraws what it finds.
     */
    private val latest = HashMap<Int, Long>()
    private var lastToken = 0L
    private const val CANCELLED = Long.MIN_VALUE

    /** A new token for a post of [id], which the post carries in [EXTRA_TOKEN]. */
    fun stamp(id: Int): Long = synchronized(lock) {
        lastToken = maxOf(lastToken + 1, SystemClock.elapsedRealtimeNanos())
        lastToken.also { latest[id] = it }
    }

    /** After the app takes [id] down. */
    fun forget(id: Int) {
        synchronized(lock) { latest[id] = CANCELLED }
    }

    private const val ACTION_REDRAW = "app.tigerduck.liveupdates.REDRAW"
    private const val EXTRA_ID = "app.tigerduck.liveupdates.id"
    private const val SHORT_CRITICAL_TEXT = "android.shortCriticalText"

    /** After a post that spells out a countdown to [targetMs]: redraw as its minute next changes. */
    fun arm(context: Context, id: Int, targetMs: Long, nowMs: Long) {
        schedule(context, id, StaticCountdown.nextChangeAt(targetMs, nowMs))
        Wake.listen(context)
    }

    /** After a post that needs no redraw, or none at all. */
    fun disarm(context: Context, id: Int) {
        PendingIntent.getBroadcast(context, id, intent(context, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let {
                context.getSystemService(AlarmManager::class.java).cancel(it)
                it.cancel()
            }
    }

    /**
     * Posts the static countdown [id] again with the minutes at [nowMs], and arms the next redraw.
     * Stops when the post is gone, its countdown is over, or the platform no longer promotes it, so
     * there is no island to show it: the app's next post decides again.
     */
    fun run(context: Context, id: Int, nowMs: Long, promoted: () -> Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return
        synchronized(lock) { runLocked(context, id, nowMs, promoted) }
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun runLocked(context: Context, id: Int, nowMs: Long, promoted: () -> Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val posted = manager.activeNotifications.firstOrNull { it.id == id && it.tag == null }?.notification ?: return
        // Not the post this process last made, or made it and since took it down: the app's own
        // post or cancel has not reached the system yet, and armed or disarmed its own redraw.
        latest[id]?.let { if (it != posted.extras.getLong(EXTRA_TOKEN)) return }
        val target = posted.extras.getLong(EXTRA_COUNTDOWN_TO)
        if (target <= nowMs || !promoted()) return
        val locale = posted.extras.getString(EXTRA_LOCALE)?.let(Locale::forLanguageTag) ?: Locale.getDefault()
        val text = StaticCountdown.format(StaticCountdown.minutesLeft(target, nowMs), locale)
        if (posted.extras.getString(SHORT_CRITICAL_TEXT) != text) {
            // A post restarts its timeout, so it is set again for what is left.
            val rebuilt = Notification.Builder.recoverBuilder(context, posted)
                .setShortCriticalText(text)
                .apply { expiryTimeoutMs(target, nowMs)?.let(::setTimeoutAfter) }
                .build()
            manager.notify(id, rebuilt)
        }
        schedule(context, id, StaticCountdown.nextChangeAt(target, nowMs))
        // Again after the process has died and the alarm started it.
        Wake.listen(context)
    }

    /** Every static countdown up now, as the screen comes on; false when there is none. */
    fun runAll(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        val ids = manager.activeNotifications
            .filter { it.tag == null && it.notification.extras.getLong(EXTRA_COUNTDOWN_TO) > 0L }
            .map { it.id }
        val now = nowMs()
        val promoted = promotedCheck(context)
        ids.forEach { run(context, it, now, promoted) }
        return ids.isNotEmpty()
    }

    fun intent(context: Context, id: Int): Intent =
        Intent(context, RedrawReceiver::class.java).setAction(ACTION_REDRAW).putExtra(EXTRA_ID, id)

    internal fun idOf(intent: Intent): Int? =
        intent.takeIf { it.action == ACTION_REDRAW && it.hasExtra(EXTRA_ID) }?.getIntExtra(EXTRA_ID, 0)

    fun promotedCheck(context: Context): () -> Boolean =
        promoted ?: { NotificationManagerCompat.from(context).canPostPromotedNotifications() }

    /**
     * Not a wake-up alarm: a minute that changed while the phone slept matters only once the
     * screen is on, and a non-wake-up alarm due in sleep fires as the phone wakes. Exact where the
     * app may set exact alarms; the library asks for no permission of its own.
     */
    // Exact only where the app holds the permission, or below Android 12, where none is needed;
    // anything else, a SecurityException included, falls back to an inexact alarm.
    @SuppressLint("MissingPermission")
    private fun schedule(context: Context, id: Int, atMs: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context,
            id,
            intent(context, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) {
                alarms.set(AlarmManager.RTC, atMs, operation)
            } else {
                alarms.setExact(AlarmManager.RTC, atMs, operation)
            }
        } catch (_: SecurityException) {
            alarms.set(AlarmManager.RTC, atMs, operation)
        }
    }

    /**
     * The screen coming on, heard only while the process runs: neither broadcast reaches a
     * receiver in a manifest. Android 14 and newer hold it for a cached process until the process
     * runs again, and the minute alarm, due in sleep, fires as the phone wakes; this only shortens
     * the wait when the process is up. Listens while any static countdown is up.
     */
    // Holds the application context alone, which lives as long as the process anyway.
    @SuppressLint("StaticFieldLeak")
    private object Wake : BroadcastReceiver() {
        /** The application it listens on; one per process, but a test runs several. */
        private var listeningOn: Context? = null
        private var lastMs = Long.MIN_VALUE

        fun listen(context: Context) {
            val app = context.applicationContext
            synchronized(this) {
                if (listeningOn === app) return
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                ContextCompat.registerReceiver(app, this, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                listeningOn = app
                lastMs = Long.MIN_VALUE
            }
        }

        override fun onReceive(context: Context, intent: Intent) {
            // Under the redraw's lock, so a post arming a countdown cannot slip in between
            // finding none and stopping.
            synchronized(lock) {
                synchronized(this) {
                    // Screen on and unlock come seconds apart; one redraw covers both.
                    val now = SystemClock.elapsedRealtime()
                    if (lastMs != Long.MIN_VALUE && now - lastMs < COALESCE_MS) return
                    lastMs = now
                }
                if (!runAll(context)) stop(context)
            }
        }

        private fun stop(context: Context) {
            synchronized(this) {
                val app = listeningOn ?: return
                try {
                    app.unregisterReceiver(this)
                } catch (_: IllegalArgumentException) {
                    // Not registered any more: nothing to undo.
                }
                listeningOn = null
                lastMs = Long.MIN_VALUE
            }
        }

        private const val COALESCE_MS = 5_000L
    }
}

/** The redraw alarm's receiver; see [Redraw]. */
internal class RedrawReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = Redraw.idOf(intent) ?: return
        Redraw.run(context, id, Redraw.nowMs(), Redraw.promotedCheck(context))
    }
}
