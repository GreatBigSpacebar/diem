/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.ui.modifier

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

@Stable
fun Modifier.dashedBorderCustom(
    width: Dp = StrokeWidthDefault,
    dashes: Array<Dp> = arrayOf(StrokeDashDefault),
    gap: Dp = dashes.first(),
    color: Color = Color.Black,
    cornerRadius: DpSize = DpSize.Zero,
    offset: Dp = 0.dp,
    cap: StrokeCap = Stroke.DefaultCap,
    join: StrokeJoin = Stroke.DefaultJoin,
    miter: Float = Stroke.DefaultMiter,
): Modifier {
    return this.drawBehind {
        drawDashedBorder(
            color = color,
            width = width,
            dashes = dashes,
            gap = gap,
            offset = offset,
            cornerRadius = cornerRadius,
            cap = cap,
            join = join,
            miter = miter
        )
    }
}

@Stable
fun Modifier.dashedBorder(
    width: Dp = StrokeWidthDefault,
    dash: Dp = StrokeDashDefault,
    gap: Dp = dash,
    color: Color = Color.Black,
    cornerRadius: DpSize = DpSize.Zero,
    offset: Dp = 0.dp,
    cap: StrokeCap = Stroke.DefaultCap,
    join: StrokeJoin = Stroke.DefaultJoin,
    miter: Float = Stroke.DefaultMiter,
): Modifier {
    return this.drawBehind {
        drawDashedBorder(
            color = color,
            width = width,
            dashes = arrayOf(dash),
            gap = gap,
            offset = offset,
            cornerRadius = cornerRadius,
            cap = cap,
            join = join,
            miter = miter
        )
    }
}

private fun DrawScope.drawDashedBorder(
    color: Color,
    width: Dp,
    dashes: Array<Dp>,
    gap: Dp,
    offset: Dp,
    cornerRadius: DpSize = DpSize.Zero,
    cap: StrokeCap = Stroke.DefaultCap,
    join: StrokeJoin = Stroke.DefaultJoin,
    miter: Float = Stroke.DefaultMiter,
) {

    val cornerRadiusX = cornerRadius.width.toPx()
    val cornerRadiusY = cornerRadius.height.toPx()
    val strokeWidth = width.toPx()


    // Width of the border
    val dashPathEffect =
        PathEffect.dashPathEffect(
            intervals = dashPattern(gap, dashes),
            phase = offset.toPx()
        )
    drawRoundRect(
        color = color,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(cornerRadiusX, cornerRadiusY),
        style = Stroke(
            width = strokeWidth,
            pathEffect = dashPathEffect,
            miter = miter,
            cap = cap,
            join = join
        )
    )
}

private fun DrawScope.dashPattern(gap: Dp, dashes: Array<Dp>): FloatArray {

    val arr = mutableListOf<Float>()
    with(arr) {
        for (dash in dashes) {
            add(dash.toPx())
            add(gap.toPx())
        }
    }
    return arr.toFloatArray()
}

private val StrokeWidthDefault = 2.dp
private val StrokeDashDefault = 4.dp