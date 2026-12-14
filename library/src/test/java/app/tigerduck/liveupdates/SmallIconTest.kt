package app.tigerduck.liveupdates

import android.app.Application
import android.graphics.Color
import android.graphics.drawable.Icon
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * One vector is enough: the library derives what a skin needs from it. An app that ships its own
 * variants gets them used instead, slot by slot.
 */
@RunWith(RobolectricTestRunner::class)
class SmallIconTest {

    private val context: Application = RuntimeEnvironment.getApplication()
    private val vector = android.R.drawable.ic_dialog_info
    private val own = android.R.drawable.ic_dialog_alert
    private val own2 = android.R.drawable.ic_dialog_email
    private val own3 = android.R.drawable.ic_dialog_map

    private fun skin(manufacturer: String) = DeviceSkin(
        36, manufacturer, manufacturer, null, null, vivoOverseas = manufacturer == "vivo",
    )

    private fun icon(skin: DeviceSkin, icon: LiveUpdateIcon = LiveUpdateIcon(vector)) =
        smallIcon(context, icon, skin, Color.YELLOW).toIcon(context)

    @Test
    fun `a skin that tints the icon gets the vector itself`() {
        val icon = icon(skin("Google"))
        assertEquals(Icon.TYPE_RESOURCE, icon.type)
        assertEquals(vector, icon.resId)
    }

    @Test
    fun `overseas vivo, Oplus and Honor get a bitmap made from the vector`() {
        for (name in listOf("vivo", "OPPO", "OnePlus", "realme", "HONOR")) {
            assertEquals(name, Icon.TYPE_BITMAP, icon(skin(name)).type)
        }
    }

    @Test
    fun `the bitmap is the size of a status bar icon`() {
        val bitmap = smallIconBitmap(context, vector, tint = Color.WHITE)
        val px = (24 * context.resources.displayMetrics.density).toInt()
        assertEquals(px, bitmap.width)
        assertEquals(px, bitmap.height)
    }

    @Test
    fun `an app's own variants are used slot by slot`() {
        val supplied = LiveUpdateIcon(vector, white = own, nonVector = own2, bitmap = own3)

        assertEquals(own, icon(skin("vivo"), supplied).resId)
        assertEquals(own2, icon(skin("OPPO"), supplied).resId)
        assertEquals(own3, icon(skin("HONOR"), supplied).resId)
        assertEquals(vector, icon(skin("Google"), supplied).resId)
    }

    @Test
    fun `Oplus takes the app's bitmap when it has no other non-vector`() {
        assertEquals(own3, icon(skin("OPPO"), LiveUpdateIcon(vector, bitmap = own3)).resId)
    }

    @Test
    fun `a missing slot is derived while the supplied ones are used`() {
        val supplied = LiveUpdateIcon(vector, white = own)

        assertEquals(own, icon(skin("vivo"), supplied).resId)
        assertEquals(Icon.TYPE_BITMAP, icon(skin("HONOR"), supplied).type)
    }
}
