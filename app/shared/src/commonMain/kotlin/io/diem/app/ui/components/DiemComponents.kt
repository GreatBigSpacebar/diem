package io.diem.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.diem.lib.entities.Priority
import core.diem.lib.entities.Status
import core.diem.lib.entities.tag.Tag
import core.diem.lib.model.ItemType
import io.diem.app.resources.Res
import io.diem.app.resources.diem_brand_mark
import io.diem.app.theme.LocalDiemTokens
import io.diem.app.theme.accentColor
import io.diem.app.theme.fadeIfComplete
import io.diem.app.theme.readableInk
import io.diem.app.theme.softContainer
import org.jetbrains.compose.resources.painterResource

@Composable
fun DiemBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    Image(
        painter = painterResource(Res.drawable.diem_brand_mark),
        contentDescription = "Diem brand mark",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp)),
    )
}

@Composable
fun PriorityIndicatorCircle(
    priority: Priority,
    modifier: Modifier = Modifier,
    isComplete: Boolean = false,
    indicatorSize: Dp = 20.dp,
) {
    val fill = priority.accentColor.fadeIfComplete(isComplete)
    val dotColor = Color(0xFF141518).copy(alpha = 0.85f)
    Box(modifier = modifier.size(indicatorSize)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isComplete) 0.65f else 1f),
        ) {
            drawCircle(color = fill, radius = size.minDimension / 2f, center = center)
            val r = size.minDimension / 10f
            when (priority) {
                Priority.Major -> {
                    drawCircle(color = dotColor, radius = r, center = center.copy(x = r * 3f))
                    drawCircle(color = dotColor, radius = r, center = center.copy(x = size.width - r * 3f))
                }
                Priority.Critical, Priority.Important, Priority.Minor -> {
                    drawCircle(color = dotColor, radius = r, center = center)
                }
                else -> Unit
            }
        }
    }
}

@Composable
fun PriorityIndicatorRail(
    priority: Priority,
    isComplete: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val baseColor = priority.accentColor.fadeIfComplete(isComplete)
    val stripeColor = Color(0xFF141518).copy(alpha = if (isComplete) 0.35f else 0.72f)
    val stripeCount = when (priority) {
        Priority.Critical -> 1
        Priority.Major -> 2
        Priority.Important, Priority.Minor -> 1
        else -> 0
    }
    val mono = LocalDiemTokens.current.monoFont

    Column(
        modifier = modifier
            .background(baseColor)
            .alpha(if (isComplete) 0.72f else 1f)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(stripeCount) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(stripeColor),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = priority.rank,
            fontFamily = mono,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = Color(0xFF111216),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun StatusPill(
    status: Status,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val accent = status.accentColor
    val bg = accent.softContainer()
    val ink = accent.readableInk()

    Surface(
        modifier = modifier.let { if (onClick != null) it.minimumInteractiveComponentSize() else it },
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        onClick = onClick ?: {},
        enabled = onClick != null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Style,
                contentDescription = "Status ${status.name}",
                tint = ink,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = status.name,
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DiemTagChip(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    leadingIcon: ImageVector = Icons.Rounded.Tag,
    trailingAction: TagChipAction? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.let {
            if (onClick != null || trailingAction != null) it.minimumInteractiveComponentSize() else it
        },
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        onClick = { (trailingAction?.onClick ?: onClick)?.invoke() },
        enabled = onClick != null || trailingAction != null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingAction != null) {
                Icon(
                    imageVector = when (trailingAction.kind) {
                        TagActionKind.Add -> Icons.Rounded.Add
                        TagActionKind.Remove -> Icons.Rounded.Close
                    },
                    contentDescription = trailingAction.contentDescription,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

enum class TagActionKind { Add, Remove }

data class TagChipAction(
    val kind: TagActionKind,
    val contentDescription: String,
    val onClick: () -> Unit,
)

@Composable
fun ItemTypeBadge(
    type: ItemType,
    modifier: Modifier = Modifier,
) {
    val color = when (type) {
        ItemType.TASK -> MaterialTheme.colorScheme.primary
        ItemType.EVENT -> MaterialTheme.colorScheme.secondary
        ItemType.WINDOW -> MaterialTheme.colorScheme.tertiary
    }
    val ink = color.readableInk()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.softContainer(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(type.iconVector, contentDescription = type.name, tint = ink, modifier = Modifier.size(12.dp))
            Text(
                text = type.name,
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

val ItemType.iconVector: ImageVector
    get() = when (this) {
        ItemType.TASK -> Icons.Rounded.TaskAlt
        ItemType.EVENT -> Icons.Rounded.Event
        ItemType.WINDOW -> Icons.Rounded.Schedule
    }

fun Tag.displayLabel(): String = simpleName.replaceFirstChar { it.titlecase() }
