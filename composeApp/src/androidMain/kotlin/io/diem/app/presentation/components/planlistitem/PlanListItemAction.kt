/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.components.planlistitem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

data class PlanListItemAction(
    val label: String = "action",
    val icon: ImageVector = Icons.Default.QuestionMark,
    val backgroundColor: Color = Color.Black,
    val foregroundColor: Color = Color.White,
    val callback: () -> Unit = {}
)


fun DrawScope.drawWithPainter(painter: VectorPainter, color: Color, size: Float) {

    with(painter) {

        draw(
            size = Size(size, size),
            colorFilter = ColorFilter.tint(color),
        )
    }
}

@Composable
fun PlanListItemIconAction(
    action: PlanListItemAction,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabel: Boolean = true,
) {
    Column(
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .then(modifier)

    ) {
        Box(
            modifier = Modifier
                .sizeIn(maxWidth = 48.dp, maxHeight = 48.dp)
                .aspectRatio(1f)
                .clip(CircleShape)
                .clickable(enabled = enabled) { action.callback() }
        ) {
            val painter = rememberVectorPainter(image = action.icon)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
            ) {

                drawCircle(
                    color = action.backgroundColor,
                    radius = size.width / 2,
                )
                translate(
                    left = size.width * 0.1f,
                    top = size.height * 0.1f,
                ) {

                    drawWithPainter(painter, action.foregroundColor, size.width * 0.8f)
                }
            }
        }
        if (showLabel)
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Clip,
                maxLines = 2,
                modifier = Modifier.sizeIn(maxWidth = 80.dp, maxHeight = (80 - 48).dp)
            )
    }
}

@Preview
@Composable
fun PlanListItemActionPreview(modifier: Modifier = Modifier) {
    PlanListItemIconAction(PlanListItemAction())
}
