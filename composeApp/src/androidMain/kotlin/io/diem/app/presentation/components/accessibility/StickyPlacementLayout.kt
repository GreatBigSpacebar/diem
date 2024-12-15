/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.components.accessibility

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMaxBy

enum class HorizontalStickyPlacement {
    Start, End;
}

enum class VerticalStickyPlacement {
    Top, Bottom;
}

const val STICKY_SLOT_ID = "STICKY ITEM"
const val CONTENT_SLOT_ID = "MAIN CONTENT"
const val DIVIDER_SLOT_ID = "DIVIDER"

@Composable
fun HorizontalStickyItemLayout(
    modifier: Modifier = Modifier,
    stickyPlacement: HorizontalStickyPlacement = when (LocalLayoutDirection.current) {
        LayoutDirection.Ltr -> HorizontalStickyPlacement.End
        else -> HorizontalStickyPlacement.Start
    },
    stickyItems: @Composable (() -> Unit)? = null,
    contentPaddingValues: PaddingValues = PaddingValues(0.dp),
    dividerThickness: Dp? = Dp.Hairline,
    dividerColor: Color = LocalContentColor.current,
    content: @Composable () -> Unit = {},
) {
    Box(modifier = Modifier.then(modifier)) {
        SubcomposeLayout(
            modifier = Modifier
                .padding(contentPaddingValues)
                .clip(RectangleShape)
        ) { constraints ->
            val accessibilityPlaceable = stickyItems?.let {
                subcompose(STICKY_SLOT_ID) {
                    it()
                }.map {
                    it.measure(constraints)
                }
            }

            val accessibilityPlaceableWidth = accessibilityPlaceable?.fastMaxBy {
                it.width
            }?.width ?: 0


            val accessibilityPlaceableHeight = accessibilityPlaceable?.fastMaxBy {
                it.height
            }?.height ?: 0
            val contentPlaceableHeight =
                subcompose(null, content).map { it.measure(constraints) }.maxBy { it.height }.height

            val layoutHeight = listOf(accessibilityPlaceableHeight, contentPlaceableHeight).max()

            val dividerPlaceable = dividerThickness?.let {

                subcompose(DIVIDER_SLOT_ID) {
                    VerticalDivider(
                        thickness = it,
                        color = dividerColor,
                        modifier = Modifier/*.fillMaxHeight()*/.padding(vertical = 0.dp)
                    )
                }.map { it.measure(constraints.copy(maxHeight = layoutHeight)) }
            }
            val dividerWidth =
                dividerPlaceable?.maxBy { it.width }?.width ?: 0
            val contentMaxWidth =
                constraints.maxWidth - ((accessibilityPlaceable?.maxBy { it.width }?.width
                    ?: 0) + dividerWidth)

            val contentPlaceable = subcompose(CONTENT_SLOT_ID) {
                content()
            }.map { it.measure(constraints.copy(maxWidth = contentMaxWidth)) }

            val contentPlaceableWidth = contentPlaceable.maxBy { it.width }.width
            val layoutWidth = accessibilityPlaceableWidth + contentPlaceableWidth


            layout(layoutWidth, contentPlaceableHeight) {
                when (stickyPlacement) {
                    HorizontalStickyPlacement.Start -> {
                        accessibilityPlaceable?.fastForEach { it.place(0, 0) }
                        dividerPlaceable?.fastForEach { it.place(accessibilityPlaceableWidth, 0) }
                        contentPlaceable.fastForEach {
                            it.place(
                                accessibilityPlaceableWidth + dividerWidth,
                                0
                            )
                        }
                    }

                    HorizontalStickyPlacement.End -> {
                        contentPlaceable.fastForEach { it.place(0, 0) }
                        dividerPlaceable?.fastForEach { it.place(contentPlaceableWidth, 0) }
                        accessibilityPlaceable?.fastForEach {
                            it.place(
                                contentPlaceableWidth + dividerWidth,
                                0
                            )
                        }
                    }
                }
            }
        }
    }
}


@Suppress("unused")
@Composable
fun VerticalStickyItemLayout(
    modifier: Modifier = Modifier,
    stickyPlacement: VerticalStickyPlacement = when (LocalLayoutDirection.current) {
        LayoutDirection.Ltr -> VerticalStickyPlacement.Bottom
        else -> VerticalStickyPlacement.Top
    },
    stickyItems: @Composable (() -> Unit)? = null,
    contentPaddingValues: PaddingValues = PaddingValues(0.dp),
    dividerThickness: Dp? = Dp.Hairline,
    dividerColor: Color = LocalContentColor.current,
    content: @Composable () -> Unit = {},
) {
    Box(modifier = Modifier.then(modifier)) {
// FIXME(" reconfigure sticky placement to arrange vertically")
        SubcomposeLayout(
            modifier = Modifier
                .padding(contentPaddingValues)
                .clip(RectangleShape)
        ) { constraints ->
            val stickyPlaceable = stickyItems?.let {
                subcompose(STICKY_SLOT_ID) {
                    it()
                }.map { it.measure(constraints) }
            }

            val accessibilityPlaceableWidth = stickyPlaceable?.fastMaxBy {
                it.width
            }?.width ?: 0


            val accessibilityPlaceableHeight = stickyPlaceable?.fastMaxBy {
                it.height
            }?.height ?: 0
            val contentPlaceableHeight =
                subcompose(null, content).map { it.measure(constraints) }.maxBy { it.height }.height

            val layoutHeight = listOf(accessibilityPlaceableHeight, contentPlaceableHeight).max()

            val dividerPlaceable = dividerThickness?.let {

                subcompose(DIVIDER_SLOT_ID) {
                    VerticalDivider(
                        thickness = it,
                        color = dividerColor,
                        modifier = Modifier/*.fillMaxHeight()*/.padding(vertical = 0.dp)
                    )
                }.map { it.measure(constraints.copy(maxHeight = layoutHeight)) }
            }
            val dividerWidth =
                dividerPlaceable?.maxBy { it.width }?.width ?: 0
            val contentMaxWidth =
                constraints.maxWidth - ((stickyPlaceable?.maxBy { it.width }?.width
                    ?: 0) + dividerWidth)

            val contentPlaceable = subcompose(CONTENT_SLOT_ID) {
                content()
            }.map { it.measure(constraints.copy(maxWidth = contentMaxWidth)) }

            val contentPlaceableWidth = contentPlaceable.maxBy { it.width }.width
            val layoutWidth = accessibilityPlaceableWidth + contentPlaceableWidth


            layout(layoutWidth, contentPlaceableHeight) {
                when (stickyPlacement) {
                    VerticalStickyPlacement.Top -> {
                        stickyPlaceable?.fastForEach { it.place(0, 0) }
                        dividerPlaceable?.fastForEach { it.place(accessibilityPlaceableWidth, 0) }
                        contentPlaceable.fastForEach {
                            it.place(
                                accessibilityPlaceableWidth + dividerWidth,
                                0
                            )
                        }
                    }

                    VerticalStickyPlacement.Bottom -> {
                        contentPlaceable.fastForEach { it.place(0, 0) }
                        dividerPlaceable?.fastForEach { it.place(contentPlaceableWidth, 0) }
                        stickyPlaceable?.fastForEach {
                            it.place(
                                contentPlaceableWidth + dividerWidth,
                                0
                            )
                        }
                    }
                }
            }
        }
    }
}