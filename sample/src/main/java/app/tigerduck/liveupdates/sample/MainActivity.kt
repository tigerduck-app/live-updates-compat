package app.tigerduck.liveupdates.sample

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.tigerduck.liveupdates.DeviceSkin
import app.tigerduck.liveupdates.LiveUpdate
import app.tigerduck.liveupdates.LiveUpdateIcon
import app.tigerduck.liveupdates.LiveUpdateSupport
import app.tigerduck.liveupdates.LiveUpdates

/** Posts a Live Update counting down, the way the library sends it on this phone. */
class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Live Updates", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        status = TextView(this).apply { setPadding(0, 0, 0, PADDING) }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PADDING, PADDING * 3, PADDING, PADDING)
            addView(status)
            addView(button("Count down 20 minutes") { post(minutes = 20, alert = true) })
            addView(button("Count down 2 minutes") { post(minutes = 2, alert = true) })
            addView(button("Update quietly (progress +10%)") { post(minutes = null, alert = false) })
            addView(button("Cancel") { LiveUpdates.cancel(this@MainActivity, ID) })
            addView(button("Promotion settings") { openPromotionSettings() })
            addView(button("Background settings") { startActivity(LiveUpdates.backgroundSettingsIntent(this@MainActivity)) })
        }
        setContentView(column)
    }

    override fun onResume() {
        super.onResume()
        val skin = DeviceSkin.current()
        // The steps load the settings apps' resources: off the main thread, as the README says.
        Thread {
            val steps = LiveUpdates.backgroundSettingsSteps(this)?.joinToString(" → ")
            runOnUiThread {
                status.text = "Support: ${LiveUpdates.support(this)}\nBackground: ${LiveUpdates.backgroundSupport(this)}" +
                    "\nSteps: $steps\n$skin"
            }
        }.start()
    }

    private var endsAt = 0L
    private var progress = 0.2f

    /** [minutes] null keeps the countdown already running. */
    private fun post(minutes: Int?, alert: Boolean) {
        val now = System.currentTimeMillis()
        if (minutes != null) {
            endsAt = now + minutes * 60_000L
            progress = 0.2f
        } else {
            progress = (progress + 0.1f).coerceAtMost(1f)
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        LiveUpdates.post(
            this,
            LiveUpdate(
                id = ID,
                channelId = CHANNEL,
                title = "Data Structures",
                text = "In class · 09:10–12:10",
                details = listOf("TR-313", "Prof. Chen"),
                countdownTo = endsAt.takeIf { it > now },
                progress = progress,
                progressColors = listOf(0xFFF5A623.toInt(), 0xFFE94E77.toInt()),
                summary = "In class · Data Structures · TR-313",
                tapIntent = open,
                icon = LiveUpdateIcon(R.drawable.ic_notification),
                color = 0xFFF5A623.toInt(),
                alert = alert,
            ),
            now,
        )
    }

    private fun openPromotionSettings() {
        val intent = when {
            LiveUpdates.support(this) == LiveUpdateSupport.UNSUPPORTED -> return
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> LiveUpdates.promotionSettingsIntent(this)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> LiveUpdates.notificationSettingsIntent(this)
            else -> return
        }
        startActivity(intent)
    }

    private fun button(label: String, onClick: (View) -> Unit) = Button(this).apply {
        text = label
        setOnClickListener(onClick)
    }

    private companion object {
        const val CHANNEL = "live_updates"
        const val ID = 1
        const val PADDING = 32
    }
}
