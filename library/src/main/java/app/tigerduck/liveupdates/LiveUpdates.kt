package app.tigerduck.liveupdates

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationManagerCompat

/** The entry point. */
public object LiveUpdates {

    /** This library's version, as published: worth putting in a bug report. */
    public const val VERSION: String = BuildConfig.VERSION

    /**
     * Posts [update], or updates the one already up with its id, the way this phone's skin needs.
     *
     * The library posts or takes down what the app asks for; deciding what to show, and when,
     * stays with the app. Without the notification permission nothing shows, and nothing throws.
     */
    public fun post(
        context: Context,
        update: LiveUpdate,
        nowMs: Long = System.currentTimeMillis(),
        skin: DeviceSkin = DeviceSkin.current(),
    ) {
        post(context, update, nowMs, skin, promoted = { NotificationManagerCompat.from(context).canPostPromotedNotifications() })
    }

    internal fun post(context: Context, update: LiveUpdate, nowMs: Long, skin: DeviceSkin, promoted: () -> Boolean) {
        // With the redraw's lock held, so a redraw never lands between this and the post it read.
        synchronized(Redraw.lock) { postLocked(context, update, nowMs, skin, promoted) }
    }

    private fun postLocked(context: Context, update: LiveUpdate, nowMs: Long, skin: DeviceSkin, promoted: () -> Boolean) {
        val token = Redraw.stamp(update.id)
        val rendered = render(context, update, skin, lazy(LazyThreadSafetyMode.NONE, promoted), nowMs, token)
        val manager = context.getSystemService(NotificationManager::class.java)
        // An alerting post replaces the old one, so the system alerts again. Otherwise only the
        // post under the other tag goes: the two are one Live Update, and only one may be up.
        val tag = if (rendered.superX) VivoSuperX.TAG else null
        if (update.alert) cancelPosts(manager, update.id) else manager.cancel(if (rendered.superX) null else VivoSuperX.TAG, update.id)
        manager.notify(tag, update.id, rendered.notification)
        val target = update.countdownTo
        if (rendered.staticCountdown && update.realTime && target != null) {
            Redraw.arm(context, update.id, target, nowMs)
        } else {
            Redraw.disarm(context, update.id)
        }
    }

    /** Takes the Live Update with [id] down, whichever way it went up. */
    public fun cancel(context: Context, id: Int) {
        synchronized(Redraw.lock) {
            Redraw.forget(id)
            cancelPosts(context.getSystemService(NotificationManager::class.java), id)
            Redraw.disarm(context, id)
        }
    }

    private fun cancelPosts(manager: NotificationManager, id: Int) {
        manager.cancel(id)
        manager.cancel(VivoSuperX.TAG, id)
    }

    /** Whether a Live Update shows as a chip or island on this phone; see [LiveUpdateSupport]. */
    public fun support(context: Context, skin: DeviceSkin = DeviceSkin.current()): LiveUpdateSupport =
        skin.liveUpdateSupport(NotificationManagerCompat.from(context).canPostPromotedNotifications())

    /**
     * The page with the app's promotion switch, for [LiveUpdateSupport.NEEDS_USER_SWITCH].
     *
     * On ColorOS that page holds all the app's notification switches, and the intent names the
     * one to highlight ([DeviceSkin.promotionSettingsHighlightKey]). Before Android 16 there is
     * no such page; [notificationSettingsIntent] is the fallback for a phone that has none.
     */
    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    public fun promotionSettingsIntent(context: Context, skin: DeviceSkin = DeviceSkin.current()): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).forApp(context.packageName, skin)

    /** The app's notification page; on ColorOS, the promotion switch is highlighted there too. */
    @RequiresApi(Build.VERSION_CODES.O)
    public fun notificationSettingsIntent(context: Context, skin: DeviceSkin = DeviceSkin.current()): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).forApp(context.packageName, skin)

    @RequiresApi(Build.VERSION_CODES.O)
    private fun Intent.forApp(packageName: String, skin: DeviceSkin): Intent = apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        skin.promotionSettingsHighlightKey?.let { putExtra(EXTRA_FRAGMENT_ARG_KEY, it) }
    }

    /** AOSP Settings' extra naming the preference to highlight, which ColorOS also reads. */
    private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
}
