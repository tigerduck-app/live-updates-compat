package app.tigerduck.liveupdates

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.Parcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * On an island that never reads the timer, the minutes are text, and the library posts them again
 * each time the minute changes, by itself: from an alarm, which starts the process if it has died,
 * and as the screen comes on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RedrawTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val xiaomi = DeviceSkin(36, "Xiaomi", "Xiaomi", null, hyperOsVersion = 3, vivoOverseas = false)
    private val pixel = DeviceSkin(36, "Google", "google", null, null, vivoOverseas = false)
    private val start = 1_800_000_000_000L
    private val target = start + 20 * MINUTE_MS

    @Before
    fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.createNotificationChannel(NotificationChannel("live", "Live", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun update(countdownTo: Long? = target, realTime: Boolean = true, title: String = "Operating Systems") = LiveUpdate(
        id = 7,
        channelId = "live",
        title = title,
        text = "In class",
        countdownTo = countdownTo,
        icon = LiveUpdateIcon(android.R.drawable.ic_dialog_info),
        realTime = realTime,
        locale = Locale.ENGLISH,
    )

    private fun post(update: LiveUpdate = update(), skin: DeviceSkin = xiaomi, now: Long = start) =
        LiveUpdates.post(context, update, now, skin, promoted = { true })

    private fun posted(): Notification? = shadowOf(manager).getNotification(null, 7)

    private fun shortText() = posted()?.extras?.getString("android.shortCriticalText")

    // Robolectric 4.18 deprecates ScheduledAlarm's public fields, but has no getter for the
    // alarm's PendingIntent, the only way to tell the redraw from another alarm.
    @Suppress("DEPRECATION")
    private fun nextRedraw(): Long? = alarms.scheduledAlarms
        .firstOrNull { it.operation != null && isRedraw(it) }?.triggerAtMs

    @Suppress("DEPRECATION")
    private fun isRedraw(alarm: org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm): Boolean =
        shadowOf(alarm.operation).savedIntent.component?.className == RedrawReceiver::class.java.name

    @Test
    fun `a static countdown arms its redraw for when the minute changes`() {
        post(now = start + 15_000)

        assertEquals("20m", shortText())
        assertEquals(start + MINUTE_MS, nextRedraw())
    }

    @Test
    fun `a chip that runs the clock needs no redraw`() {
        post(skin = pixel)

        assertNull(nextRedraw())
    }

    @Test
    fun `a post that stops counting down takes its redraw away`() {
        post()
        post(update(countdownTo = null))

        assertNull(nextRedraw())
    }

    @Test
    fun `cancel takes the redraw away`() {
        post()
        LiveUpdates.cancel(context, 7)

        assertNull(nextRedraw())
    }

    @Test
    fun `the redraw writes the new minute and arms the next one`() {
        post()

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { true })

        assertEquals("19m", shortText())
        assertEquals(start + 2 * MINUTE_MS, nextRedraw())
    }

    @Test
    fun `the redraw keeps the rest of the post`() {
        post()
        // As the system hands it back: a copy, not the object the library posted.
        val before = parceled(requireNotNull(posted()))
        manager.notify(7, before)
        val `when` = before.`when`
        val groupAlertBehavior = before.groupAlertBehavior

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { true })

        val after = requireNotNull(posted())
        assertEquals("19m", after.extras.getString("android.shortCriticalText"))
        assertEquals("Operating Systems", after.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("In class", after.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertEquals(`when`, after.`when`)
        assertTrue(after.extras.getBoolean("android.requestPromotedOngoing"))
        assertTrue(after.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue(after.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertTrue(after.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(groupAlertBehavior, after.groupAlertBehavior)
        assertEquals("live", after.channelId)
    }

    @Test
    fun `a redraw that reads a post the app has since replaced leaves the new one alone`() {
        post()
        val old = parceled(requireNotNull(posted()))
        post(update(title = "Computer Networks"))
        // The system has not caught up with the app's post when the redraw reads it back.
        manager.notify(7, old)

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { true })

        assertEquals("20m", shortText())
    }

    @Test
    fun `a redraw that reads a post the app has since cancelled does not bring it back`() {
        post()
        val old = parceled(requireNotNull(posted()))
        LiveUpdates.cancel(context, 7)
        manager.notify(7, old)

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { true })

        assertEquals("20m", shortText())
        assertNull(nextRedraw())
    }

    @Test
    fun `the redraw sets the timeout again, since a post restarts it`() {
        post()

        Redraw.run(context, 7, nowMs = target - 5 * MINUTE_MS, promoted = { true })

        assertEquals(5 * MINUTE_MS + 10_000L, posted()?.timeoutAfter)
    }

    @Test
    fun `a countdown on a held clock is not redrawn`() {
        post(update(realTime = false))

        assertEquals("20m", shortText())
        assertNull(nextRedraw())
    }

    @Test
    fun `the redraw stops at the end of the countdown`() {
        post()
        Redraw.disarm(context, 7)

        Redraw.run(context, 7, nowMs = target, promoted = { true })

        assertNull(nextRedraw())
    }

    @Test
    fun `the redraw stops when the island is gone`() {
        post()
        Redraw.disarm(context, 7)

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { false })

        assertEquals("20m", shortText())
        assertNull(nextRedraw())
    }

    @Test
    fun `nothing is posted again once the app has taken it down`() {
        post()
        manager.cancel(7)

        Redraw.run(context, 7, nowMs = start + MINUTE_MS, promoted = { true })

        assertNull(posted())
    }

    @Test
    fun `the screen coming on redraws at once`() {
        post()
        Redraw.nowMs = { start + 3 * MINUTE_MS }
        Redraw.promoted = { true }
        try {
            context.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
            shadowOf(Looper.getMainLooper()).idle()
        } finally {
            Redraw.nowMs = System::currentTimeMillis
            Redraw.promoted = null
        }

        assertEquals("17m", shortText())
    }

    @Test
    fun `the alarm's receiver redraws the post it names`() {
        post()
        Redraw.nowMs = { start + 2 * MINUTE_MS }
        Redraw.promoted = { true }
        try {
            RedrawReceiver().onReceive(context, Redraw.intent(context, 7))
        } finally {
            Redraw.nowMs = System::currentTimeMillis
            Redraw.promoted = null
        }

        assertNotNull(posted())
        assertEquals("18m", shortText())
    }

    private fun parceled(notification: Notification): Notification {
        val parcel = Parcel.obtain()
        try {
            notification.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            return Notification.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}
