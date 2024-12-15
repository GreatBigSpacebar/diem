/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.locations.planviewer.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.diem.app.presentation.components.planlistitem.surface
import io.diem.app.presentation.components.priorityindicator.PrioritySymbol

@Preview
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InfoBlock(
    modifier: Modifier = Modifier,
    label: String = "Lorem",
    text: String = "Lorem Ipsum",
    showLabel: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentColor: Color = Color.Black,
    containerColor: Color = Color.White,
    shape: Shape = RoundedCornerShape(8.dp),
    symbol: @Composable() (Dp) -> Unit = { PrioritySymbol(size = it) },
) {
    CompositionLocalProvider(
        LocalContentColor provides contentColor,
    ) {
        Box(
            modifier = Modifier
                .surface(
                    color = containerColor,
                    shape = shape
                )
                .then(modifier)
                .combinedClickable(
                    onClick = onClick ?: {},
                    enabled = onClick != null,
                    onLongClick = onLongClick,
                    role = Role.Button,
                    onLongClickLabel = null,
                    onDoubleClick = null,
                )
        ) {
            Column(
                modifier = Modifier
                    .padding(8.dp)
                    .requiredHeight(100.dp)
                    .requiredWidth(76.dp)
                    .combinedClickable(onClick = { }, enabled = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!showLabel) {
                    Text(
                        label,
                        maxLines = 1,
                        style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)
                    )
                    Spacer(Modifier.requiredHeight(8.dp))
                }
                symbol(LocalSymbolSize.current)
                Spacer(Modifier.requiredHeight(8.dp))
                Text(
                    text,
                    style = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InfoBarLayout(modifier: Modifier = Modifier) {
// TODO()

}

@Composable
private fun InfoBlockLayout(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
// TODO()

}

@Composable
private fun ExpandedInfoBlockLayout(
    modifier: Modifier = Modifier,
    label: String = "Lorem",
    text: String = "Lorem Ipsum",
) {

// TODO()
    SubcomposeLayout { constraints ->

        layout(constraints.maxWidth, constraints.maxHeight) {


        }
    }

}

@Composable
private fun MinimizedInfoBlock(
    modifier: Modifier = Modifier,
    text: String = "Lorem Ipsum",
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentColor: Color = Color.Black,
    containerColor: Color = Color.White,
    shape: Shape = RoundedCornerShape(8.dp),
    symbol: @Composable() () -> Unit = { PrioritySymbol() },
) {
// TODO()
}


private val SymbolSizeDefault = 24.dp

val LocalSymbolSize = compositionLocalOf { SymbolSizeDefault }