package app.tigerduck.liveupdates

import android.Manifest
import android.app.ActivityManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LiveUpdatesTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val now = System.currentTimeMillis()
    private val vivo = DeviceSkin(36, "vivo", "vivo", null, null, vivoOverseas = true, vivoOsVersion = 7.0f)

    @Before
    fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.createNotificationChannel(NotificationChannel("live", "Live", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun update(endsInMs: Long?, alert: Boolean = false) = LiveUpdate(
        id = 7,
        channelId = "live",
        title = "Operating Systems",
        countdownTo = endsInMs?.let { now + it },
        icon = LiveUpdateIcon(android.R.drawable.ic_dialog_info),
        alert = alert,
    )

    @Test
    fun `a SuperX post goes up under vivo's tag, a promoted one under none`() {
        LiveUpdates.post(context, update(endsInMs = 20 * MINUTE_MS), now, vivo)
        assertNotNull(superX())
        assertNull(untagged())

        LiveUpdates.post(context, update(endsInMs = null), now, vivo)
        assertNull("the SuperX post outlives the promoted one replacing it", superX())
        assertNotNull(untagged())

        LiveUpdates.post(context, update(endsInMs = 19 * MINUTE_MS), now, vivo)
        assertNull("the promoted post outlives the SuperX one replacing it", untagged())
        assertNotNull(superX())
    }

    @Test
    fun `an alerting post still leaves one Live Update up`() {
        LiveUpdates.post(context, update(endsInMs = null), now, vivo)
        LiveUpdates.post(context, update(endsInMs = 20 * MINUTE_MS, alert = true), now, vivo)

        assertNull(untagged())
        assertNotNull(superX())
    }

    @Test
    fun `cancel takes it down whichever way it went up`() {
        LiveUpdates.post(context, update(endsInMs = 20 * MINUTE_MS), now, vivo)
        LiveUpdates.cancel(context, 7)
        assertNull(superX())

        LiveUpdates.post(context, update(endsInMs = null), now, vivo)
        LiveUpdates.cancel(context, 7)
        assertNull(untagged())
    }

    @Test
    fun `background support reads Android's restriction and the battery whitelist`() {
        val activities = shadowOf(context.getSystemService(ActivityManager::class.java))
        val power = shadowOf(context.getSystemService(PowerManager::class.java))

        assertEquals(BackgroundSupport.NEEDS_USER_SWITCH, LiveUpdates.backgroundSupport(context, vivo))
        power.setIgnoringBatteryOptimizations(context.packageName, true)
        assertEquals(BackgroundSupport.ALLOWED, LiveUpdates.backgroundSupport(context, vivo))
        activities.setBackgroundRestricted(true)
        assertEquals(BackgroundSupport.NEEDS_USER_SWITCH, LiveUpdates.backgroundSupport(context, vivo))
    }

    @Test
    fun `the background settings open App info with its battery row highlighted`() {
        val intent = LiveUpdates.backgroundSettingsIntent(context)

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:${context.packageName}"), intent.data)
        assertEquals("battery", intent.getStringExtra(":settings:fragment_args_key"))
    }

    private fun superX(): Notification? = shadowOf(manager).getNotification(VivoSuperX.TAG, 7)

    private fun untagged(): Notification? = shadowOf(manager).getNotification(null, 7)

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}
