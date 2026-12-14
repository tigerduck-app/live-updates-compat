package app.tigerduck.liveupdates

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BackgroundSettingsStepsTest {

    private fun skin(manufacturer: String) =
        DeviceSkin(36, manufacturer, manufacturer, oneUiVersion = null, hyperOsVersion = null, vivoOverseas = false)

    @Test
    fun `vivo's path runs from App info's battery row to its allow choice`() {
        // Names read from the vivo V60 Lite's Settings and IqooPowerSaving (OriginOS 6).
        assertEquals(
            listOf(
                SettingsLabel("com.android.settings", "vivo_power_usage_summary_title"),
                SettingsLabel("com.iqoo.powersaving", "background_power_manage"),
                SettingsLabel("com.iqoo.powersaving", "allow_background_power_consumption"),
            ),
            skin("vivo").backgroundSwitchPath,
        )
    }

    @Test
    fun `the Oplus ROM's path is one page shorter`() {
        // Names read from the OPPO Reno 11's Settings and Battery (ColorOS 16.0.5).
        for (vendor in listOf("OPPO", "OnePlus", "realme")) {
            assertEquals(
                vendor,
                listOf(
                    SettingsLabel("com.android.settings", "power_management"),
                    SettingsLabel("com.oplus.battery", "power_control_allow_15"),
                ),
                skin(vendor).backgroundSwitchPath,
            )
        }
    }

    @Test
    fun `other skins have no path to show`() {
        assertNull(skin("Google").backgroundSwitchPath)
        assertNull(skin("samsung").backgroundSwitchPath)
    }

    @Test
    fun `every label is read, or none is shown`() {
        val path = skin("OPPO").backgroundSwitchPath!!
        val names = mapOf("power_management" to "耗電管理", "power_control_allow_15" to "完全允許背景行為")

        assertEquals(listOf("耗電管理", "完全允許背景行為"), settingsSteps(path) { names[it.name] })
        // A ROM that renamed one string would leave a path with a hole in it: show none.
        assertNull(settingsSteps(path) { if (it.name == "power_management") "耗電管理" else null })
    }

    @Test
    fun `a phone without the vendor's apps shows no steps`() {
        val context: Application = RuntimeEnvironment.getApplication()

        assertNull(LiveUpdates.backgroundSettingsSteps(context, skin("vivo")))
        assertNull(LiveUpdates.backgroundSettingsSteps(context, skin("Google")))
    }
}
