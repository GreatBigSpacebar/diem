/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.components.tagchip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.entities.tag.dsl.NewTag
import core.diem.lib.entities.tag.ext.asHighlightTag
import core.diem.lib.entities.tag.ext.asPriorityTag
import core.diem.lib.entities.tag.ext.asStatusTag
import core.diem.lib.entities.tag.ext.asTag
import core.diem.lib.entities.tag.ext.resolveKind
import io.diem.app.presentation.components.planlistitem.surface
import io.diem.app.presentation.components.priorityindicator.PriorityIndicatorCircle
import io.diem.app.ui.modifier.dashedBorder
import io.diem.app.ui.theme.bg
import io.diem.app.ui.theme.color
import io.diem.app.ui.theme.copy
import io.diem.app.ui.theme.desaturate
import io.diem.app.ui.theme.fg

@Preview
@Composable
fun TagChip(
    @PreviewParameter(PossibleTags::class) tag: Tag,
    modifier: Modifier = Modifier,
    enableDecision: Boolean = false,
    decision: TagChipDecision? = TagChipDecision.Add,
    onClick: (() -> Unit)? = null,
    onDecision: () -> Unit = {},
    iconSize: Dp = 12.dp
) {
    val symbolColor: Color = when (tag.kind()) {
        Tag.Kind.Generic -> MaterialTheme.colorScheme.primary
        Tag.Kind.Highlight -> tag.asHighlightTag().color
        Tag.Kind.Category -> Color.Black
        Tag.Kind.Priority -> tag.asPriorityTag().priority.color
        Tag.Kind.Status -> tag.asStatusTag().status.color
    }


    val decisionIcon = when (decision) {
        TagChipDecision.Add -> Icons.Default.Add
        TagChipDecision.Create -> Icons.Outlined.NewLabel
        TagChipDecision.Remove -> Icons.Default.Remove
        else -> null
    }

    CompositionLocalProvider(LocalContentColor provides symbolColor) {
        val decisionColor = when {
            (decision == TagChipDecision.Remove) -> Color(0xFF002AFF)
            else -> Color(0xFF00FF5D)
        }.copy(saturation = 0.7f, brightness = 0.6f)
        val fg =
            LocalContentColor.current.fg.desaturate(tag.kind() == Tag.Kind.Category && !enableDecision)
        val bg = fg.bg.desaturate(tag.kind() == Tag.Kind.Category && !enableDecision)


        val iconModifier = Modifier.size(iconSize)
        val leadingSymbol: @Composable () -> Unit = when (tag.kind()) {
            Tag.Kind.Highlight -> {
                { Icon(Icons.Default.Favorite, "", iconModifier) }
            }

            Tag.Kind.Category -> {
                { Icon(Icons.Default.Category, "", iconModifier) }
            }

            Tag.Kind.Status -> {
                { Icon(Icons.Default.Style, "", iconModifier) }
            }

            Tag.Kind.Generic -> {
                {
                    Icon(
                        Icons.Default.Tag,
                        "",
                        iconModifier,
                        tint = if (enableDecision) decisionColor else LocalContentColor.current
                    )
                }
            }

            Tag.Kind.Priority -> {
                { PriorityIndicatorCircle(tag.asPriorityTag().priority, indicatorSize = iconSize) }
            }
        }
        Box(modifier = Modifier
            .then(modifier)
            .surface(
                shape = CircleShape,
                color = bg.desaturate(),
                border = if (decision == TagChipDecision.Create) null else BorderStroke(
                    1.dp, if (enableDecision) decisionColor else fg
                ),
            )
            .let {
                if (decision == TagChipDecision.Create) it.dashedBorder(
                    color = decisionColor,
                    cornerRadius = DpSize(999.dp, 999.dp),
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
                else it
            }
            .clickable(enabled = onClick != null, onClick = { onClick?.invoke() })
        ) {
            Row(
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(iconSize / 4, 2.dp)
            ) {
                val spacerModifier = Modifier.padding(horizontal = 2.dp)
                //  Leading Icon
                leadingSymbol()
                //  Content
                Spacer(spacerModifier)
                Text(
                    tag.resolveKind().simpleName,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    color = LocalContentColor.current.fg,
                    fontSize = 12.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Normal
                )
                Spacer(spacerModifier)
                //  Trailing Icon
                if (enableDecision) {
                    decision?.let {
                        Icon(
                            decisionIcon!!,
                            "",
                            tint = decisionColor,
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onDecision)
                                .size(iconSize)
                        )
                    }
                }
            }
        }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun TagSearchInputField(
    modifier: Modifier = Modifier,
    query: String = "", //"example tag".formalTag().readableTag(false).wrap("'"),
    onQueryChange: (String) -> Unit = {},
    enabled: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() },
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    BasicTextField(value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .focusRequester(focusRequester)
            .fillMaxWidth(),
        enabled = enabled,
        interactionSource = interactionSource,
        decorationBox = @Composable { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = query,
                innerTextField = innerTextField,
                enabled = enabled,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                colors = SearchBarDefaults.inputFieldColors(),
                container = {
                    Box(
                        Modifier.surface(
                            CircleShape,
                            LocalContentColor.current.bg.desaturate(),
                            BorderStroke(1.dp, LocalContentColor.current)
                        )
                    )
                },
                placeholder = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("search tags")
                        Icon(
                            Icons.Default.Search, "",
                            Modifier
                                .offset(y = 1.dp)
                                .size(20.dp)
                        )
                    }
                },
            )
        }
    )
}

enum class TagChipDecision {
    Add, Create, Remove;
}

class PossibleTags : PreviewParameterProvider<Tag> {
    override val values: Sequence<Tag>
        get() = sequenceOf(
            Priority.Major.asTag(), Status.Waiting.asTag(), Tag.Category("Work"), Tag.HighlightTag

        )
}

@Preview
@Composable
fun TagNotFoundChip(
    modifier: Modifier = Modifier,
    tag: String = "ganglea",
) {
    TagChip(
        tag = NewTag(tag).build(),
        modifier = modifier,
        enableDecision = true,
        decision = TagChipDecision.Create
    )
}

@Preview
@Composable
fun TagFoundChip(
    modifier: Modifier = Modifier,
    tag: String = "ganglea",
) {
    TagChip(
        tag = NewTag(tag).build(),
        modifier = modifier,
        enableDecision = true,
        decision = TagChipDecision.Add
    )
}

@Preview
@Composable
private fun TagExistsChip(
    modifier: Modifier = Modifier,
    tag: String = "ganglea",
) {

    TagChip(
        tag = NewTag(tag).build(),
        modifier = modifier,
        enableDecision = true,
        decision = TagChipDecision.Remove
    )
}

val Ox = compositionLocalOf { }