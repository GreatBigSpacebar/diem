/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.components.priorityindicator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import core.diem.lib.entities.Priority
import io.diem.app.ui.theme.color
import io.diem.app.ui.theme.fadeComplete

@Preview()
@Composable
fun PriorityIndicatorPreview() {
    Column {
        PriorityIndicatorCircle(priority = Priority.Casual, isComplete = false)
        PriorityIndicatorCircle(priority = Priority.Casual, isComplete = true)
        PriorityIndicatorCircle(priority = Priority.Major, isComplete = false)
        PriorityIndicatorCircle(priority = Priority.Major, isComplete = true)
        PriorityIndicatorCircle(priority = Priority.Essential, isComplete = false)
        PriorityIndicatorCircle(priority = Priority.Essential, isComplete = true)
        PriorityIndicatorCircle(priority = Priority.Unassigned, isComplete = false)
        PriorityIndicatorCircle(priority = Priority.Unassigned, isComplete = true)
    }
}

@Preview
@Composable
fun PrioritySymbol(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = LocalContentColor.current,
) {

    Box(
        Modifier
            .then(modifier)
            .size(size)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape.copy(CornerSize(size)))
        ) {
            val dotRadius = (this.size.width / 10)
            val mainCircleStroke = Stroke(width = dotRadius * 2)

            //  Main Circle
            drawCircle(
                color, radius = this.size.width / 2, center, style = mainCircleStroke
            )

            //  Dot Circle

            drawCircle(
                color = color,
                radius = dotRadius,
                center = center.copy(x = dotRadius * 3f)
            )

            drawCircle(
                color = color,
                radius = dotRadius,
                center = center.copy(x = this.size.width - dotRadius * 3f)
            )
        }
    }
}

@Composable
fun PriorityIndicatorCircle(
    priority: Priority,
    modifier: Modifier = Modifier,
    isComplete: Boolean = false,
    dotColor: Color = Color(0xFF000000),
    indicatorSize: Dp = 24.dp
) {
    Box(
        Modifier
            .size(indicatorSize)
            .then(modifier)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isComplete) 0.7f else 1f)
        ) {

            //  Main Circle
            drawCircle(priority.color.fadeComplete(isComplete), radius = size.width / 2, center)

            //  Dot Circle
            when (priority) {

                //  2 dots
                Priority.Major -> {
                    drawCircle(
                        color = dotColor,
                        radius = (size.width / 10),
                        center = center.copy(x = (size.width / 10) * 3f)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = (size.width / 10),
                        center = center.copy(x = size.width - (size.width / 10) * 3f)
                    )
                }

                //  1 dots
                Priority.Minor,
                Priority.Important,
                Priority.Critical
                -> {
                    drawCircle(dotColor, radius = (size.width / 10), center)
                }

                //  no dots
                else -> {}
            }
        }
    }
}

@Preview
@Composable
fun PriorityIndicatorBox(
    modifier: Modifier = Modifier,
    priority: Priority = Priority.Major,
    isComplete: Boolean = false,
    alphabeticalRanking: Boolean = true,
) {

    val stripeColor = Color.Black
    val dividerHeight = 6.dp
    val spacerHeight = 12.dp
    val stripeCount =
        when (priority) {
            Priority.Critical -> 1
            Priority.Essential -> 0
            Priority.Major -> 2
            Priority.Important -> 1
            Priority.Significant -> 0
            Priority.Minor -> 1
            Priority.Casual -> 0
            Priority.Unassigned -> 0
        }
    val rank = if (priority == Priority.Unassigned) "?" else {
        if (alphabeticalRanking) priority.rank else "${priority.ordinal + 1}"
    }


    Box(
        modifier = Modifier
            .then(modifier)
            .background(priority.color.fadeComplete(isComplete))
            .alpha(if (isComplete) 0.7f else 1f)

    ) {
        AnimatedVisibility(visible = true) {
            Column(modifier = Modifier) {
                Spacer(modifier = Modifier.heightIn(max = spacerHeight, min = 4.dp))
                repeat(stripeCount) {
                    Spacer(modifier = Modifier.heightIn(max = spacerHeight, min = 4.dp))
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth(), thickness = (dividerHeight),
                        color = stripeColor
                    )
                }
            }
        }
        AnimatedVisibility(visible = true, modifier = Modifier.align(Alignment.BottomCenter)) {
            Text(
                text = rank,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}