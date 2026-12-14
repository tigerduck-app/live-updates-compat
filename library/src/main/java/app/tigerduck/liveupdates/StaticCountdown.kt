package app.tigerduck.liveupdates

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.Locale

/**
 * The countdown for an island that shows a fixed string instead of running a clock: HyperOS,
 * ColorOS and OriginOS, see [DeviceSkin.chipShowsStaticText].
 *
 * Whole minutes, rounded up, so the text never runs ahead of the clock: with thirty seconds left
 * it still reads one minute. Nothing redraws it between posts, which is why there is no seconds
 * field to go stale, and why it is posted again at [nextChangeAt].
 */
internal object StaticCountdown {
    private const val MINUTE_MS = 60_000L

    fun minutesLeft(targetMs: Long, nowMs: Long): Long =
        (targetMs - nowMs + MINUTE_MS - 1) / MINUTE_MS

    /** The moment [minutesLeft] next drops by one. */
    fun nextChangeAt(targetMs: Long, nowMs: Long): Long {
        val intoMinute = (targetMs - nowMs) % MINUTE_MS
        return nowMs + if (intoMinute == 0L) MINUTE_MS else intoMinute
    }

    /** "38m" / "38分鐘", "1h 50m" / "1小時50分鐘": ICU carries every locale. */
    @RequiresApi(Build.VERSION_CODES.N)
    fun format(minutes: Long, locale: Locale): String {
        val formatter = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.NARROW)
        val hours = Measure(minutes / 60, MeasureUnit.HOUR)
        val rest = Measure(minutes % 60, MeasureUnit.MINUTE)
        return when {
            minutes < 60 -> formatter.format(rest)
            minutes % 60 == 0L -> formatter.format(hours)
            else -> formatter.formatMeasures(hours, rest)
        }
    }
}
