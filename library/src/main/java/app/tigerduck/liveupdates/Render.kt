package app.tigerduck.liveupdates

import android.app.Notification
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.os.ConfigurationCompat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * A Live Update built for one skin: the [notification], whether it is a [superX] post (and so
 * goes up under [VivoSuperX.TAG]), and whether it spells its countdown out as text, which then
 * needs posting again each time the minute changes ([staticCountdown]).
 */
internal class Rendered(val notification: Notification, val superX: Boolean, val staticCountdown: Boolean)

/**
 * Builds [update] for [skin] at [nowMs]. [promoted] is the platform's
 * `canPostPromotedNotifications()`, asked only if a decision needs it: it is a call into the
 * system server.
 *
 * Promotion is never a precondition for posting. A post the platform does not promote is still
 * the Live Update, as an ordinary ongoing notification in the shade. It decides only whether the
 * island workarounds are worth sending.
 *
 * The platform promotes a post only when every one of its conditions holds: it asks for
 * promotion, is ongoing, has a title, uses a style it promotes (none, BigTextStyle, CallStyle,
 * MetricStyle or ProgressStyle), is no group summary, has no custom views, and is **not
 * colorized**. The last fails silently, so this never colorizes.
 */
internal fun render(
    context: Context,
    update: LiveUpdate,
    skin: DeviceSkin,
    promoted: Lazy<Boolean>,
    nowMs: Long,
    token: Long = 0L,
): Rendered {
    val icon = smallIcon(context, update.icon, skin, update.color)
    val builder = NotificationCompat.Builder(context, update.channelId)
        .setSmallIcon(icon)
        .setContentTitle(update.title)
        .setContentText(update.text)
        .setContentIntent(update.tapIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .apply {
            update.color?.let(::setColor)
            if (!update.alert) setSilent(true)
        }

    // No short critical text except on the islands that need it: the chip shows the first of
    // short critical text, a metric and `when`, and only the last ticks by itself.
    val target = update.countdownTo ?: 0L
    val countingDown = target > nowMs
    // On vivo the countdown goes to SuperX instead, which runs it itself; asking for promotion
    // as well would send it down the AOSP path, which shows the title.
    // Not for a held clock: SuperX counts down in real time, past an end that never comes.
    val superX = countingDown && skin.islandRunsSuperXCountdown && update.realTime
    builder.setRequestPromotedOngoing(!superX)
    // Only while the platform promotes the post: with ColorOS's switch off there is no island,
    // and the per-minute posts would be spent on text nobody sees.
    // ICU's MeasureFormat came in Android 7.0; a chip needs Android 16, so this only says so to lint.
    val staticCountdown = countingDown && !superX && skin.chipShowsStaticText &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && promoted.value
    if (countingDown) {
        builder.setUsesChronometer(true).setWhen(target)
        // Android 6 runs the chronometer up only: no countdown, but still the end's time.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) builder.setChronometerCountDown(true)
        if (update.realTime) expiryTimeoutMs(target, nowMs)?.let(builder::setTimeoutAfter)
        if (staticCountdown) {
            val locale = update.locale ?: ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()
            builder.setShortCriticalText(StaticCountdown.format(StaticCountdown.minutesLeft(target, nowMs), locale))
            // What the redraw reads back, with nothing else to go on after the process has died.
            builder.addExtras(
                Bundle().apply {
                    putLong(Redraw.EXTRA_COUNTDOWN_TO, target)
                    putString(Redraw.EXTRA_LOCALE, locale.toLanguageTag())
                    putLong(Redraw.EXTRA_TOKEN, token)
                },
            )
        }
    } else {
        builder.setShowWhen(false)
    }

    // The bar holds whatever fraction was last posted; the app posts again to move it.
    val filled = update.progress?.takeUnless { it.isNaN() }?.let { (it * PROGRESS_MAX).roundToInt().coerceIn(0, PROGRESS_MAX) }
    filled?.let { builder.setProgress(PROGRESS_MAX, it, false) }
    applyStyle(builder, update, filled, skin.cardHidesTextBehindClock && promoted.value)

    samsungNowBarExtras(context, skin)?.let(builder::addExtras)
    if (superX) {
        val line = update.summary ?: listOfNotNull(update.text, update.title).joinToString(" · ")
        // The island draws the small icon too, in the colors it has.
        val image = icon.toIcon(context)
        builder.addExtras(
            VivoSuperX.extras(context, target - nowMs, line.toString(), image, update.tapIntent, SystemClock.elapsedRealtime()),
        )
    }

    update.customize?.invoke(builder)
    return Rendered(builder.build(), superX, staticCountdown)
}

/**
 * The expanded layout. ColorOS draws a promoted post as its own Live Alerts card: the title, then
 * one slot holding the countdown or the text, never both, then the sub text; it shows no big
 * text, and draws a bar only for a ProgressStyle. So there the details go in the sub text and the
 * bar in a ProgressStyle. Elsewhere the details are big text.
 */
private fun applyStyle(builder: NotificationCompat.Builder, update: LiveUpdate, filled: Int?, colorOsCard: Boolean) {
    if (colorOsCard) {
        filled?.let {
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressSegments(segments(update.progressColors))
                    .setProgress(it),
            )
        }
        if (update.details.isNotEmpty()) builder.setSubText(update.details.joinToString(" · "))
    } else if (update.details.isNotEmpty()) {
        builder.setStyle(NotificationCompat.BigTextStyle().bigText(update.details.joinToString("\n")))
    }
}

/**
 * The bar's segments, [PROGRESS_MAX] long in all: one in the notification's own color without
 * [colors], else one per color, the length shared out evenly and the first taking what is left.
 */
private fun segments(colors: List<Int>): List<NotificationCompat.ProgressStyle.Segment> {
    if (colors.isEmpty()) {
        return listOf(NotificationCompat.ProgressStyle.Segment(PROGRESS_MAX).setColor(Notification.COLOR_DEFAULT))
    }
    val each = PROGRESS_MAX / colors.size
    return colors.mapIndexed { index, color ->
        val length = if (index == 0) PROGRESS_MAX - each * (colors.size - 1) else each
        NotificationCompat.ProgressStyle.Segment(length).setColor(color or 0xFF000000.toInt())
    }
}

/** The bar's denominator; percent reads well enough. */
private const val PROGRESS_MAX = 100
