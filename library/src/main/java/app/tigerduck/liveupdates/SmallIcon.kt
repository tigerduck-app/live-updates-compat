package app.tigerduck.liveupdates

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * The small icon [skin] needs, from [icon]: the app's own variant for the slot when it has one,
 * else one made from the vector. [color] is the notification's, which a made bitmap takes; white
 * on overseas vivo, so its status bar tints it as it tints every other app's.
 */
internal fun smallIcon(context: Context, icon: LiveUpdateIcon, skin: DeviceSkin, @ColorInt color: Int?): IconCompat =
    when {
        skin.statusBarKeepsColoredSmallIcon ->
            icon.white?.let { resource(context, it) } ?: made(context, icon.vector, WHITE)
        skin.islandWhitensVectorSmallIcon ->
            (icon.nonVector ?: icon.bitmap)?.let { resource(context, it) } ?: made(context, icon.vector, color)
        skin.islandGraysNonBitmapSmallIcon ->
            icon.bitmap?.let { resource(context, it) } ?: made(context, icon.vector, color)
        else -> resource(context, icon.vector)
    }

private fun resource(context: Context, @DrawableRes res: Int) = IconCompat.createWithResource(context, res)

private fun made(context: Context, @DrawableRes vector: Int, @ColorInt tint: Int?) =
    IconCompat.createWithBitmap(smallIconBitmap(context, vector, tint))

/**
 * [vector] drawn into a status bar icon's 24 dp square, in [tint] if there is one. Kept: the same
 * few icons are drawn on every post.
 */
internal fun smallIconBitmap(context: Context, @DrawableRes vector: Int, @ColorInt tint: Int?): Bitmap {
    val px = (ICON_DP * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
    val key = Triple(vector, tint, px)
    synchronized(bitmaps) { bitmaps.get(key) }?.let { return it }
    val drawable = requireNotNull(ContextCompat.getDrawable(context, vector)) { "no drawable $vector" }.mutate()
    if (tint != null) DrawableCompat.setTint(drawable, tint)
    val bitmap = createBitmap(px, px)
    drawable.setBounds(0, 0, px, px)
    drawable.draw(Canvas(bitmap))
    synchronized(bitmaps) { bitmaps.put(key, bitmap) }
    return bitmap
}

private val bitmaps = LruCache<Triple<Int, Int?, Int>, Bitmap>(8)

private const val ICON_DP = 24
private const val WHITE = 0xFFFFFFFF.toInt()
