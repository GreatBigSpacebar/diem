/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.ui.theme


import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.PriorityGroup
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.min

val HighlightColor: Color = Color(0xFFF2BF49)

val Tag.HighlightTag.color
    get() = HighlightColor
val UnassignedColor = Color(0xFFAEAEAE)
val PriorityGroup.color: Color
    get() = when (this) {
        PriorityGroup.Unassigned -> UnassignedColor
        PriorityGroup.High -> Color(0xFFCC142D)
        PriorityGroup.Medium -> Color(0xFF1489CC)
        PriorityGroup.Low -> Color(0xFF14CC83)
    }
val Priority.color: Color
    get() = group.color

val Status.color: Color
    get() = when (this) {
        Status.Unassigned -> UnassignedColor
        Status.Complete -> Color(0xFF12B327)
        Status.Active, Status.Waiting -> Color(0xFF129DB3)
        Status.OnHold -> Color(0xFFCCA714)
        Status.Cancelled -> Color(0xFFCC3914)
    }

fun Color.fadeComplete(isComplete: Boolean): Color {
    return if (isComplete) lerp(this, Color(0xFFAEAEAE), 0.5f) else this
}


val Color.fg: Color
    get() = copy(saturation = 0.8f, brightness = 0.2f)
val Color.bg: Color
    get() = copy(saturation = 0.2f, brightness = 1f)

// Convert Color (RGB) to HSB
fun Color.toHSB(): FloatArray {
    val r = red
    val g = green
    val b = blue

    val max = max(r, max(g, b))
    val min = min(r, min(g, b))

    val delta = max - min
    val hsb = FloatArray(3)

    // Hue
    hsb[0] = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta) % 6
        max == g -> ((b - r) / delta) + 2
        else -> ((r - g) / delta) + 4
    }
    hsb[0] = (hsb[0] * 60).let { if (it < 0) it + 360 else it }

    // Saturation
    hsb[1] = if (max == 0f) 0f else delta / max

    // Brightness
    hsb[2] = max

    return hsb
}

// Convert HSB to Color (RGB)
fun hsbToColor(hue: Float, saturation: Float, brightness: Float): Color {
    val c = brightness * saturation
    val x = c * (1 - ((hue / 60) % 2 - 1).absoluteValue)
    val m = brightness - c

    val (r, g, b) = when {
        hue < 60 -> listOf(c, x, 0f)
        hue < 120 -> listOf(x, c, 0f)
        hue < 180 -> listOf(0f, c, x)
        hue < 240 -> listOf(0f, x, c)
        hue < 300 -> listOf(x, 0f, c)
        else -> listOf(c, 0f, x)
    }

    return Color(r + m, g + m, b + m)
}

fun Color.copy(
    hue: Float? = null,
    saturation: Float? = null,
    brightness: Float? = null,
    alpha: Float? = null,
): Color {
    // Use the provided values or fallback to the current values
    val newHue = (hue ?: this.hue).coerceIn(0f, 360f)
    val newSaturation = (saturation ?: this.saturation).coerceUnit()
    val newBrightness = (brightness ?: this.brightness).coerceUnit()
    val newAlpha = (alpha ?: this.alpha).coerceUnit()

    // Convert back to Color
    return hsbToColor(newHue, newSaturation, newBrightness).copy(alpha = newAlpha)
}

@Suppress("SpellCheckingInspection")
@Immutable
data class HSBA(
    val hue: Float = 0f,
    val saturation: Float = 1.0f,
    val brightness: Float = 1.0f,
    val alpha: Float = 1.0f,
)

val HSBA.color: Color
    get() = hsbToColor(
        hue.coerceIn(0f, 360f),
        saturation.coerceUnit(),
        brightness.coerceUnit()
    ).copy(alpha = alpha.coerceUnit())

@Suppress("SpellCheckingInspection")
val Color.hsba: HSBA
    get() = toHSB().let {
        HSBA(
            it[0],
            it[1],
            it[2],
            this.alpha
        )
    }

// Extension property for Hue
val Color.hue: Float
    get() = this.toHSB()[0]

// Extension property for Saturation
val Color.saturation: Float
    get() = this.toHSB()[1]

// Extension property for Brightness
val Color.brightness: Float
    get() = this.toHSB()[2]

val Color.zeroSaturation
    get() = copy(saturation = 0f)


fun Color.desaturate(condition: Boolean = true) = if (condition) zeroSaturation else this

private fun Float.coerceUnit(unsigned: Boolean = true) =
    this.coerceIn(if (unsigned) 0f else -1f, 1f)

