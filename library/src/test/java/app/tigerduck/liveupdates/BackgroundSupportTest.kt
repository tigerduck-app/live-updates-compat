package app.tigerduck.liveupdates

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundSupportTest {

    private fun skin(manufacturer: String = "Google", sdkInt: Int = 36) =
        DeviceSkin(sdkInt, manufacturer, manufacturer, oneUiVersion = null, hyperOsVersion = null, vivoOverseas = false)

    @Test
    fun `Android's own restriction holds the app back on every skin`() {
        for (manufacturer in listOf("Google", "vivo", "OPPO")) {
            assertEquals(
                manufacturer,
                BackgroundSupport.NEEDS_USER_SWITCH,
                skin(manufacturer).backgroundSupport(restricted = true, ignoringBatteryOptimizations = true),
            )
        }
    }

    @Test
    fun `vivo and ColorOS hold the app back until it is on the battery whitelist`() {
        // Measured on a vivo V60 Lite (OriginOS 6) and an OPPO Reno 11 (ColorOS 16.0.5): their own
        // "allow background" choice puts the app on the whitelist, and their default leaves it off.
        for (manufacturer in listOf("vivo", "OPPO", "OnePlus", "realme")) {
            assertEquals(
                manufacturer,
                BackgroundSupport.NEEDS_USER_SWITCH,
                skin(manufacturer).backgroundSupport(restricted = false, ignoringBatteryOptimizations = false),
            )
            assertEquals(
                manufacturer,
                BackgroundSupport.ALLOWED,
                skin(manufacturer).backgroundSupport(restricted = false, ignoringBatteryOptimizations = true),
            )
        }
    }

    @Test
    fun `elsewhere the whitelist is not needed`() {
        assertEquals(
            BackgroundSupport.ALLOWED,
            skin("Google").backgroundSupport(restricted = false, ignoringBatteryOptimizations = false),
        )
        assertEquals(
            BackgroundSupport.ALLOWED,
            skin("samsung").backgroundSupport(restricted = false, ignoringBatteryOptimizations = false),
        )
    }

    @Test
    fun `older vivo and ColorOS ROMs are read the same way, unmeasured`() {
        // A wrong guess here asks for a switch already on; the platform's answer would hide one that is off.
        for (manufacturer in listOf("vivo", "OPPO", "OnePlus", "realme")) {
            val old = skin(manufacturer, sdkInt = 33)
            assertEquals(
                manufacturer,
                BackgroundSupport.NEEDS_USER_SWITCH,
                old.backgroundSupport(restricted = false, ignoringBatteryOptimizations = false),
            )
            assertEquals(manufacturer, BackgroundSupport.ALLOWED, old.backgroundSupport(restricted = false, ignoringBatteryOptimizations = true))
            assertEquals(manufacturer, BackgroundSupport.NEEDS_USER_SWITCH, old.backgroundSupport(restricted = true, ignoringBatteryOptimizations = true))
        }
    }
}
