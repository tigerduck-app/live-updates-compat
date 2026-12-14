package app.tigerduck.liveupdates

import android.app.Application
import android.app.Notification
import android.graphics.Color
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class RenderTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private val now = 1_800_000_000_000L

    private fun skin(manufacturer: String = "Google", vivoOsVersion: Float? = null) = DeviceSkin(
        sdkInt = 36,
        manufacturer = manufacturer,
        brand = manufacturer,
        oneUiVersion = if (manufacturer == "samsung") 90000 else null,
        hyperOsVersion = if (manufacturer == "Xiaomi") 3 else null,
        vivoOverseas = manufacturer == "vivo",
        vivoOsVersion = vivoOsVersion,
    )

    private fun update(
        endsInMs: Long? = 20 * MINUTE_MS,
        alert: Boolean = false,
        realTime: Boolean = true,
        customize: ((NotificationCompat.Builder) -> Unit)? = null,
    ) = LiveUpdate(
        id = 7,
        channelId = "live",
        title = "Operating Systems",
        text = "In class · 10:20–12:10",
        details = listOf("TR-614", "Prof. Lin"),
        countdownTo = endsInMs?.let { now + it },
        progress = 0.5f,
        progressColors = listOf(Color.RED, Color.BLUE),
        icon = LiveUpdateIcon(android.R.drawable.ic_dialog_info),
        color = Color.YELLOW,
        alert = alert,
        realTime = realTime,
        locale = Locale.ENGLISH,
        customize = customize,
    )

    private fun render(update: LiveUpdate, skin: DeviceSkin = skin(), promoted: Boolean = true) =
        render(context, update, skin, lazy { promoted }, now)

    @Test
    fun `stock Android gets a promoted post whose chip runs the countdown itself`() {
        val r = render(update())
        val n = r.notification

        assertFalse(r.superX)
        assertFalse(r.staticCountdown)
        assertTrue(n.extras.getBoolean(REQUEST_PROMOTED))
        assertNull("the chip shows the first of short text and `when`", n.extras.getCharSequence(SHORT_TEXT))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(now + 20 * MINUTE_MS, n.`when`)
        assertEquals(20 * MINUTE_MS + 10_000L, n.timeoutAfter)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals(NotificationCompat.CATEGORY_STATUS, n.category)
        assertEquals("TR-614\nProf. Lin", n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
        assertEquals(50, n.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(Color.YELLOW, n.color)
    }

    @Test
    fun `an island that never reads the timer gets the minutes as text`() {
        val r = render(update(), skin("Xiaomi"))

        assertTrue(r.staticCountdown)
        assertEquals("20m", r.notification.extras.getCharSequence(SHORT_TEXT)?.toString())
    }

    @Test
    fun `minutes round up so the text never runs ahead of the clock`() {
        val r = render(update(endsInMs = 19 * MINUTE_MS + 1_000), skin("Xiaomi"))

        assertEquals("20m", r.notification.extras.getCharSequence(SHORT_TEXT)?.toString())
    }

    @Test
    fun `with promotion off there is no island to spell the minutes out on`() {
        val r = render(update(), skin("Xiaomi"), promoted = false)

        assertFalse(r.staticCountdown)
        assertNull(r.notification.extras.getCharSequence(SHORT_TEXT))
    }

    @Test
    fun `ColorOS's card gets the details as sub text and the bar as ProgressStyle`() {
        val n = render(update(), skin("OPPO")).notification

        assertEquals("TR-614 · Prof. Lin", n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())
        assertNull("the card never shows big text", n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        assertEquals(
            "androidx.core.app.NotificationCompat\$ProgressStyle",
            n.extras.getString(NotificationCompat.EXTRA_COMPAT_TEMPLATE),
        )
    }

    @Test
    fun `ColorOS with promotion off is an ordinary row with big text`() {
        val n = render(update(), skin("OPPO"), promoted = false).notification

        assertEquals("TR-614\nProf. Lin", n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
        assertNull(n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
    }

    @Test
    fun `Samsung gets the one extra that admits it to the Now Bar`() {
        val n = render(update(), skin("samsung")).notification

        assertTrue(n.extras.getBoolean("android.ongoingActivityNoti.automation"))
        assertEquals(context.packageName, n.extras.getString("android.ongoingActivityNoti.automationPackage"))
        assertFalse(render(update()).notification.extras.containsKey("android.ongoingActivityNoti.automation"))
    }

    @Test
    fun `overseas vivo gets the countdown as SuperX, not promoted`() {
        val r = render(update(), skin("vivo", vivoOsVersion = 7.0f))
        val n = r.notification

        assertTrue(r.superX)
        assertFalse(r.staticCountdown)
        assertFalse(n.extras.getBoolean(REQUEST_PROMOTED))
        assertNull(n.extras.getCharSequence(SHORT_TEXT))
        val countdown = JSONObject(
            n.extras.getBundle("notification.superx.shortInfos")!!.getString("notification.superx.shortInfos.coreInfoShort")!!,
        )
        assertTrue(countdown.getBoolean("countDown"))
        assertEquals(
            (SystemClock.elapsedRealtime() + 20 * MINUTE_MS).toDouble(),
            countdown.getLong("base").toDouble(),
            1_000.0,
        )
        assertEquals(
            "In class · 10:20–12:10 · Operating Systems",
            n.extras.getBundle("notification.superx.baseInfos")?.getString("notification.superx.baseInfos.content"),
        )
    }

    @Test
    fun `a summary replaces the SuperX line`() {
        val n = render(update().copy(summary = "In class · OS · TR-614"), skin("vivo", vivoOsVersion = 7.0f)).notification

        assertEquals(
            "In class · OS · TR-614",
            n.extras.getBundle("notification.superx.baseInfos")?.getString("notification.superx.baseInfos.content"),
        )
    }

    @Test
    fun `vivo with no countdown stays the promoted post`() {
        val r = render(update(endsInMs = null), skin("vivo", vivoOsVersion = 7.0f))

        assertFalse(r.superX)
        assertTrue(r.notification.extras.getBoolean(REQUEST_PROMOTED))
    }

    @Test
    fun `a countdown already over shows no clock and sets no timeout`() {
        val n = render(update(endsInMs = -1_000)).notification

        assertFalse(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(0L, n.timeoutAfter)
    }

    @Test
    fun `a post close to its end lives at least the floor past posting`() {
        val n = render(update(endsInMs = 5_000)).notification

        assertEquals(30_000L + 10_000L, n.timeoutAfter)
    }

    @Test
    fun `a countdown on a held clock sets no timeout`() {
        assertEquals(0L, render(update(realTime = false)).notification.timeoutAfter)
    }

    @Test
    fun `a countdown on a held clock is not handed to SuperX, which would run it in real time`() {
        val r = render(update(realTime = false), skin("vivo", vivoOsVersion = 7.0f))

        assertFalse(r.superX)
        assertTrue(r.notification.extras.getBoolean(REQUEST_PROMOTED))
        assertEquals("20m", r.notification.extras.getCharSequence(SHORT_TEXT)?.toString())
    }

    @Test
    fun `a progress that is not a number shows no bar`() {
        val n = render(update().copy(progress = 0f / 0f)).notification

        assertEquals(0, n.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test
    fun `only an alerting post may make a sound`() {
        val silent = render(update()).notification
        val alerting = render(update(alert = true)).notification

        assertEquals(NotificationCompat.GROUP_ALERT_SUMMARY, silent.groupAlertBehavior)
        assertEquals(NotificationCompat.GROUP_ALERT_ALL, alerting.groupAlertBehavior)
    }

    @Test
    fun `customize runs last, over what the library set`() {
        val n = render(update(customize = { it.setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setColor(Color.GREEN) })).notification

        assertEquals(NotificationCompat.VISIBILITY_PUBLIC, n.visibility)
        assertEquals(Color.GREEN, n.color)
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val REQUEST_PROMOTED = "android.requestPromotedOngoing"
        const val SHORT_TEXT = "android.shortCriticalText"
    }
}
