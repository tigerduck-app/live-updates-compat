package app.tigerduck.liveupdates

/**
 * Whether the app may run in the background, which the minute redraws and the app's own
 * alarms need, and what the user can do about it.
 */
public enum class BackgroundSupport {
    /**
     * Nothing this library can read holds the app back. On vivo and ColorOS that means the app
     * is on the battery-optimization whitelist, which their "allow background" choice puts it
     * on; an app that put itself there (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), or a
     * user who did from Android's own list, reads as allowed with the vendor's choice unchanged.
     */
    ALLOWED,

    /**
     * Android's own background restriction is on, or the skin's battery manager holds the app
     * back until the user allows it ([DeviceSkin.batteryManagerHoldsBackground]).
     * [LiveUpdates.backgroundSettingsIntent] opens the way to the switch that fixes it.
     */
    NEEDS_USER_SWITCH,
}

/**
 * This skin's answer, given the platform's [restricted] (`ActivityManager.isBackgroundRestricted()`)
 * and [ignoringBatteryOptimizations] (`PowerManager.isIgnoringBatteryOptimizations(packageName)`).
 */
public fun DeviceSkin.backgroundSupport(restricted: Boolean, ignoringBatteryOptimizations: Boolean): BackgroundSupport =
    when {
        restricted -> BackgroundSupport.NEEDS_USER_SWITCH
        batteryManagerHoldsBackground && !ignoringBatteryOptimizations -> BackgroundSupport.NEEDS_USER_SWITCH
        else -> BackgroundSupport.ALLOWED
    }
