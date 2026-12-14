// The way from App info to the switch that lets an app run in the background, on the
// skins whose own battery manager holds it back and that let no other app open the
// switch's page (vivo's needs a signature|privileged permission, ColorOS's is not
// exported). An app can only open App info with its battery row highlighted; from
// there the user has to find their way, so the app tells them where to tap, in the
// words the phone shows.
//
// Those words come from the phone's own settings apps, read in the system language:
// the user reads them on a page in that language, whatever language the app is in.
// A table of translations would be wrong more often than not. The Chinese labels on a
// vivo V60 Lite are 「電量」→「背景耗電管理」→「允許背景耗電」 and on an OPPO Reno 11
// 「耗電管理」→「完全允許背景行為」, none of which an English source would suggest.

package app.tigerduck.liveupdates

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.os.ConfigurationCompat

/** A string in another package's resources, by name: its numeric id changes between builds. */
internal data class SettingsLabel(val packageName: String, val name: String)

/**
 * The labels on the way from App info's battery row to the switch, in the order they are
 * tapped, or null where the way is not known.
 *
 * Read from the resource tables of a vivo V60 Lite (OriginOS 6: Settings and
 * IqooPowerSaving) and an OPPO Reno 11 (ColorOS 16.0.5: Settings and Battery), matched to the
 * pages by their layouts. App info's battery row on ColorOS is its own `power_management`
 * (`app_info_settings_oplus`), not AOSP's `battery_details_title`.
 */
internal val DeviceSkin.backgroundSwitchPath: List<SettingsLabel>?
    get() = when {
        isVivo -> listOf(
            SettingsLabel(SETTINGS, "vivo_power_usage_summary_title"),
            SettingsLabel(VIVO_POWER, "background_power_manage"),
            SettingsLabel(VIVO_POWER, "allow_background_power_consumption"),
        )
        isOplus -> listOf(
            SettingsLabel(SETTINGS, "power_management"),
            SettingsLabel(OPLUS_BATTERY, "power_control_allow_15"),
        )
        else -> null
    }

/** Every label on [path] as [read] finds it, or null if any is missing: a path with a hole misleads. */
internal fun settingsSteps(path: List<SettingsLabel>, read: (SettingsLabel) -> String?): List<String>? =
    path.map { read(it) ?: return null }

/**
 * [label] as its own package shows it in the system language, or null when the package, the
 * string or the visibility to read it is missing.
 */
// By name on purpose: another package's ids are not ours to compile against.
@SuppressLint("DiscouragedApi")
internal fun Context.readInSystemLanguage(label: SettingsLabel): String? = try {
    val other = createPackageContext(label.packageName, 0)
    val config = Configuration(other.resources.configuration)
    ConfigurationCompat.setLocales(config, ConfigurationCompat.getLocales(Resources.getSystem().configuration))
    val resources = other.createConfigurationContext(config).resources
    val id = resources.getIdentifier(label.name, "string", label.packageName)
    if (id == 0) null else resources.getString(id).takeIf { it.isNotBlank() }
} catch (_: PackageManager.NameNotFoundException) {
    null
} catch (_: Resources.NotFoundException) {
    null
} catch (_: SecurityException) {
    null
}

private const val SETTINGS = "com.android.settings"
private const val VIVO_POWER = "com.iqoo.powersaving"
private const val OPLUS_BATTERY = "com.oplus.battery"
