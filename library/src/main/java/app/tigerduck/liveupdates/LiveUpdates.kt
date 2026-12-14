package app.tigerduck.liveupdates

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/** The entry point. */
public object LiveUpdates {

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
    public fun promotionSettingsIntent(context: Context, skin: DeviceSkin = DeviceSkin.current()): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).forApp(context.packageName, skin)

    /** The app's notification page; on ColorOS, the promotion switch is highlighted there too. */
    public fun notificationSettingsIntent(context: Context, skin: DeviceSkin = DeviceSkin.current()): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).forApp(context.packageName, skin)

    private fun Intent.forApp(packageName: String, skin: DeviceSkin): Intent = apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        skin.promotionSettingsHighlightKey?.let { putExtra(EXTRA_FRAGMENT_ARG_KEY, it) }
    }

    /** AOSP Settings' extra naming the preference to highlight, which ColorOS also reads. */
    private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
}
