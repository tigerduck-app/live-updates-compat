package app.tigerduck.liveupdates

import androidx.annotation.DrawableRes

/**
 * The small icon. [vector] alone is enough: where a skin draws a vector wrong, the library makes
 * what it needs from it at run time. An app that ships its own variant for a slot gets it used
 * instead; slots left null are made from [vector].
 */
public class LiveUpdateIcon(
    /** A vector drawable, as every notification's small icon. */
    @param:DrawableRes @get:DrawableRes public val vector: Int,
    /**
     * For overseas vivo, whose status bar draws a small icon in its own colors unless every pixel
     * is gray ([DeviceSkin.statusBarKeepsColoredSmallIcon]). Made from [vector] in white.
     */
    @param:DrawableRes @get:DrawableRes public val white: Int? = null,
    /**
     * For ColorOS, whose island paints a VectorDrawable white and draws anything else as it is
     * ([DeviceSkin.islandWhitensVectorSmallIcon]), such as [vector] in an `<inset>`. Falls back
     * to [bitmap], then to [vector] drawn into a bitmap in the notification's color.
     */
    @param:DrawableRes @get:DrawableRes public val nonVector: Int? = null,
    /**
     * For MagicOS, whose island grays every small icon but a bitmap
     * ([DeviceSkin.islandGraysNonBitmapSmallIcon]): one color, so its status bar still tints it.
     * Made from [vector] in the notification's color.
     */
    @param:DrawableRes @get:DrawableRes public val bitmap: Int? = null,
)
