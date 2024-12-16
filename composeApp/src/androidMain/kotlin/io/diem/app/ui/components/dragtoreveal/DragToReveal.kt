/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.ui.components.dragtoreveal

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.diem.app.ui.components.dragtoreveal.HorizontalDragValue.Center
import io.diem.app.ui.components.dragtoreveal.HorizontalDragValue.End
import io.diem.app.ui.components.dragtoreveal.HorizontalDragValue.Start
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


/**
 * MirroredOrder
 *
 * Utility object defining mirrored order irrespective of layout direction
 * (eg: `RTL` & `LTR`) to accommodate alternative layout standards.
 */
object MirroredOrder {

    interface Horizontal

    @Stable
    val StartToEnd = object : Horizontal {}

    @Stable
    val EndToStart = object : Horizontal {}

    interface Vertical

    @Stable
    val TopToBottom = object : Vertical {}

    @Stable
    val BottomToTop = object : Vertical {}

}


/**
 * Horizontal drag value
 *
 * enum masking anchor position values of [DragToRevealContainer]
 *
 * @property Start
 * @property Center
 * @property End
 */
enum class HorizontalDragValue { Start, Center, End; }

/**
 * drag to reveal container
 *
 * @param modifier
 * @param enabled enables the drag to reveal interaction
 * @param order defines the horizontal order of the [start], [end], and
 *    [content] sections
 * @param dragAnimationSpec the animation spec used for the drag animation
 * @param start the content hidden at the start of the main content
 * @param end the content hidden at the end of the main content
 * @param content the main content
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DragToRevealContainer(

    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    order: MirroredOrder.Horizontal = MirroredOrder.StartToEnd,
    dragAnimationSpec: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = null
    ),
    start: (@Composable (currentPosition: HorizontalDragValue, updatePosition: CoroutineScope.(HorizontalDragValue) -> Unit) -> Unit)? = null,
    end: (@Composable (currentPosition: HorizontalDragValue, updatePosition: CoroutineScope.(HorizontalDragValue) -> Unit) -> Unit)? = null,
    content: @Composable (currentPosition: HorizontalDragValue, updatePosition: CoroutineScope.(HorizontalDragValue) -> Unit) -> Unit,
) {

    // determine whether drag to reveal is allowed
    val dragAllowed = enabled && (start != null || end != null)

    // initialize variables for width & offset calculation
    var contentWidthPx by remember {
        mutableFloatStateOf(0f)
    }
    var startWidthPx by remember {
        mutableFloatStateOf(0f)
    }
    var endWidthPx by remember {
        mutableFloatStateOf(0f)
    }

    // define anchors
    val anchors = remember(contentWidthPx, startWidthPx, endWidthPx) {
        DraggableAnchors {
            //  determine horizontal offset based on order
            when (order) {
                MirroredOrder.StartToEnd -> {
                    Start at startWidthPx
                    End at -endWidthPx
                }

                MirroredOrder.EndToStart -> {
                    Start at -startWidthPx
                    End at endWidthPx
                }
            }
            // center offset remains the same
            Center at 0f
        }
    }
    //  initialize draggable state
    val draggableState = remember {
        AnchoredDraggableState(
            initialValue = Center,
            anchors = anchors,
            positionalThreshold = {
                it / 3
            },
            velocityThreshold = { contentWidthPx / 2 },
            animationSpec = dragAnimationSpec,
        )
    }

    // updatePosition callback
    val updatePosition = fun CoroutineScope.(targetPosition: HorizontalDragValue) {
        launch {
            draggableState.animateTo(targetPosition)
        }
    }


    //  modifier to host drag to reveal interaction
    val anchoredDraggableModifier = Modifier
        .anchoredDraggable(draggableState, Orientation.Horizontal)
        .offset {
            IntOffset(
                //  discard offset if drag is not allowed
                if (dragAllowed) draggableState
                    .requireOffset()
                    .toInt() else 0, y = 0
            )
        }

    var rect by remember { (mutableStateOf(Rect(Offset(0f, 0f), Size(100f, 20f)))) }


//    outer container box
    Box(
        modifier = Modifier
            .then(modifier)
            .clipToBounds() // prevents rendering outside of container bounds
    ) {
        //  actual content container
        SubcomposeLayout(
            Modifier
                .then(anchoredDraggableModifier) // apply drag to reveal interaction
        ) { constraints ->

            val mainContent = subcompose(
                MainContentSlotID
            ) {
                content(draggableState.currentValue, updatePosition)
            }.map { mainMeasurable ->
                mainMeasurable.measure(constraints)
            }

            val startContent = start?.let { start ->
                subcompose(StartContentSlotID) {
                    start(
                        draggableState.currentValue, updatePosition
                    )
                }.map { startMeasurable ->
                    startMeasurable.measure(
                        constraints.copy(
                            maxWidth = mainContent.maxBy { it.width }.width,
                            maxHeight = mainContent.maxBy { it.height }.height
                        )
                    )
                }
            }

            val endContent = end?.let { end ->
                subcompose(EndContentSlotID) {
                    end(
                        draggableState.currentValue, updatePosition
                    )
                }.map { endMeasurable ->
                    endMeasurable.measure(
                        constraints.copy(
                            maxWidth = mainContent.maxBy { it.width }.width,
                            maxHeight = mainContent.maxBy { it.height }.height
                        )
                    )
                }
            }

            contentWidthPx = mainContent.maxBy { it.width }.width.toFloat()
            startWidthPx = (startContent?.maxBy { it.width }?.width ?: 0).toFloat()
            endWidthPx = (endContent?.maxBy { it.width }?.width ?: 0).toFloat()

            layout(
                width = mainContent.maxBy { it.width }.width,
                height = mainContent.maxBy { it.height }.height
            ) {

                when (order) {
                    MirroredOrder.StartToEnd -> {
                        startContent?.let {
                            it.forEach { placeable ->
                                placeable.place(-placeable.width, 0)
                            }
                        }
                        endContent?.let {
                            it.forEach { placeable ->
                                placeable.place(constraints.maxWidth, 0)
                            }
                        }
                    }

                    MirroredOrder.EndToStart -> {
                        startContent?.let {
                            it.forEach { placeable ->
                                placeable.place(constraints.maxWidth, 0)
                            }
                        }
                        endContent?.let {
                            it.forEach { placeable ->
                                placeable.place(-placeable.width, 0)
                            }
                        }
                    }
                }
                mainContent.forEach { placeable ->
                    placeable.place(0, 0, 1f)
                }
            }
        }
    }
    SideEffect {
        draggableState.updateAnchors(
            anchors
        )
    }
}


fun Offset.isOutside(size: Size): Boolean = x > size.width || x < 0
        || y > size.height || y < 0

private const val MainContentSlotID = "Main Content"
private const val StartContentSlotID = "Start Content"
private const val EndContentSlotID = "End Content"

@Preview
@Composable
private fun DragToRevealPreview() {
    Column(
        Modifier.padding(20.dp)
    ) {
        Spacer(
            modifier = Modifier.height(100.dp)
        )
        DragToRevealContainer(
            modifier = Modifier,
            start = { _, _ ->
                Text(
                    text = "Start StartStartStart",
                    style = MaterialTheme.typography.headlineLarge,
                )
            },
            end = { _, _ ->
                Text(
                    text = "End",
                    style = MaterialTheme.typography.headlineLarge,
                )
            },

            ) { currentPosition, updatePosition ->
            val scope = rememberCoroutineScope()
            Text(
                text = "Main",
                style = MaterialTheme.typography.headlineLarge,
            )
            SideEffect {
                scope.launch {
                    if (currentPosition == Start) {
                        delay(100L)
                        updatePosition(Center)
                    }
                }
            }
        }
    }
}
