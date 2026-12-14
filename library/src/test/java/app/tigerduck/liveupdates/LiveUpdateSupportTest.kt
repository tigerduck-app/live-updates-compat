package app.tigerduck.liveupdates

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveUpdateSupportTest {

    private fun skin(sdkInt: Int = 36, manufacturer: String = "Google", oneUiVersion: Int? = null) =
        DeviceSkin(sdkInt, manufacturer, manufacturer, oneUiVersion, hyperOsVersion = null, vivoOverseas = false)

    @Test
    fun `a granted promotion on a skin with a chip is supported`() {
        assertEquals(LiveUpdateSupport.SUPPORTED, skin().liveUpdateSupport(canPostPromoted = true))
    }

    @Test
    fun `a refused promotion on a skin with a chip is a switch the user can turn on`() {
        // ColorOS ships the per-app switch off: the API says false until it is on.
        assertEquals(
            LiveUpdateSupport.NEEDS_USER_SWITCH,
            skin(manufacturer = "OPPO").liveUpdateSupport(canPostPromoted = false),
        )
    }

    @Test
    fun `no chip is unsupported whatever the platform says`() {
        assertEquals(LiveUpdateSupport.UNSUPPORTED, skin(sdkInt = 35).liveUpdateSupport(canPostPromoted = false))
        assertEquals(
            LiveUpdateSupport.UNSUPPORTED,
            skin(manufacturer = "samsung", oneUiVersion = 80000).liveUpdateSupport(canPostPromoted = true),
        )
    }
}
