package app.tigerduck.liveupdates

/** Whether a Live Update shows as a chip or island on this phone, and what the user can do about it. */
public enum class LiveUpdateSupport {
    /** The chip or island shows. */
    SUPPORTED,

    /**
     * The skin has a chip, but the app's promotion access is off: revoked, or never turned on,
     * as ColorOS ships it. [LiveUpdates.promotionSettingsIntent] opens the switch that fixes it.
     */
    NEEDS_USER_SWITCH,

    /**
     * No chip at all, and no setting changes that. The Live Update still posts, as an ordinary
     * ongoing notification in the shade. Don't send the user to a settings page for this.
     */
    UNSUPPORTED,
}

/**
 * This skin's answer, given the platform's [canPostPromoted]
 * (`NotificationManagerCompat.canPostPromotedNotifications()`).
 */
public fun DeviceSkin.liveUpdateSupport(canPostPromoted: Boolean): LiveUpdateSupport = when {
    !hasChip -> LiveUpdateSupport.UNSUPPORTED
    canPostPromoted -> LiveUpdateSupport.SUPPORTED
    else -> LiveUpdateSupport.NEEDS_USER_SWITCH
}
