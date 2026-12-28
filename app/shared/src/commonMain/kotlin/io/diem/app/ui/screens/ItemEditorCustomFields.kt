package io.diem.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.diem.lib.model.Attachment
import core.diem.lib.model.AttachmentSource
import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.FieldId
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.InputParsing
import core.diem.lib.model.ItemId
import core.diem.lib.model.validateFieldValue
import io.diem.app.ui.components.DiemDatePickerDialog
import io.diem.app.ui.components.DiemTimePickerDialog
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemCustomFieldsSection(
    itemId: ItemId,
    wsFields: List<CustomFieldDefinition>,
    customFieldsMap: Map<FieldId, FieldValue>,
    allItemAttachments: List<Attachment>,
    today: LocalDate,
    onUpdateField: (FieldId, FieldValue?) -> Unit,
    onPickFileForField: (FieldId) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onDeleteAttachment: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        wsFields.forEach { def ->
            val current = customFieldsMap[def.id]
            val displayLabel = if (def.required) "${def.name} *" else def.name
            val softWarning = if (current != null) validateFieldValue(def, current) else null
            val missingRequired = def.required && InputParsing.isFieldValueMissing(current)

            when (def.type) {
                FieldType.CHECKBOX -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = (current as? FieldValue.Bool)?.value == true,
                            onCheckedChange = { onUpdateField(def.id, FieldValue.Bool(it)) },
                        )
                        Text(displayLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                FieldType.RATING -> {
                    val currentRating = ((current as? FieldValue.Number)?.scaledValue ?: 0L).toInt().coerceIn(0, def.maxRating)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (currentRating > 0) "$displayLabel ($currentRating/${def.maxRating})" else displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (star in 1..def.maxRating) {
                                val filled = star <= currentRating
                                IconButton(
                                    onClick = {
                                        val next = if (star == currentRating) 0L else star.toLong()
                                        onUpdateField(def.id, if (next == 0L) null else FieldValue.Number(next))
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = "Rate $star of ${def.maxRating}",
                                        tint = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (missingRequired) {
                            Text("Required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                FieldType.PROGRESS -> {
                    val pct = ((current as? FieldValue.Number)?.scaledValue ?: 0L).coerceIn(0L, 100L)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(displayLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                "$pct%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = { onUpdateField(def.id, FieldValue.Number(it.roundToLong().coerceIn(0L, 100L))) },
                            valueRange = 0f..100f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                FieldType.NUMBER, FieldType.MONEY -> {
                    val initialText = remember(itemId, def.id) {
                        val n = (current as? FieldValue.Number)?.scaledValue
                        if (n == null) "" else formatScaledEditable(n, def.decimals)
                    }
                    var text by remember(itemId, def.id) { mutableStateOf(initialText) }
                    val hint = if (def.type == FieldType.MONEY) def.currency else "Number"
                    val unparseable = text.isNotBlank() && InputParsing.parseScaledNumber(text, def.decimals) == null
                    OutlinedTextField(
                        value = text,
                        onValueChange = { raw ->
                            text = raw
                            if (raw.isBlank()) {
                                onUpdateField(def.id, null)
                            } else {
                                InputParsing.parseScaledNumber(raw, def.decimals)?.let { scaled ->
                                    onUpdateField(def.id, FieldValue.Number(scaled))
                                }
                            }
                        },
                        label = { Text("$displayLabel ($hint)") },
                        placeholder = { Text(if (def.decimals > 0) "0.${"0".repeat(def.decimals)}" else "0") },
                        isError = missingRequired,
                        supportingText = when {
                            missingRequired -> ({ Text("Required field") })
                            unparseable -> ({ Text("Tip: enter a number like 12${if (def.decimals > 0) ".50" else ""}") })
                            softWarning != null -> ({ Text("Note: $softWarning") })
                            else -> null
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FieldType.DATE -> {
                    val existingDate = current as? FieldValue.Date
                    var dateText by remember(itemId, def.id) {
                        mutableStateOf(existingDate?.date?.toString().orEmpty())
                    }
                    var timeText by remember(itemId, def.id) {
                        mutableStateOf(existingDate?.time?.let(InputParsing::formatTime24).orEmpty())
                    }
                    var showDatePicker by remember(itemId, def.id) { mutableStateOf(false) }
                    var showTimePicker by remember(itemId, def.id) { mutableStateOf(false) }

                    val parsedDate = InputParsing.parseForgivingDate(dateText, today)
                    val parsedTime = InputParsing.parseForgivingTime(timeText)
                    val softDateTip = dateText.isNotBlank() && parsedDate == null

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(displayLabel, style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(parsedDate?.toString() ?: "Pick date", maxLines = 1, softWrap = false)
                            }
                            if (parsedDate != null) {
                                OutlinedButton(onClick = { showTimePicker = true }) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(parsedTime?.let(InputParsing::formatTime24) ?: "Add time", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = dateText,
                                onValueChange = { raw ->
                                    dateText = raw
                                    if (raw.isBlank()) {
                                        onUpdateField(def.id, null)
                                    } else {
                                        InputParsing.parseForgivingDate(raw, today)?.let { ld ->
                                            val lt = InputParsing.parseForgivingTime(timeText)
                                            onUpdateField(def.id, FieldValue.Date(ld, lt))
                                        }
                                    }
                                },
                                label = { Text("Date", maxLines = 1, softWrap = false) },
                                placeholder = { Text("today, 12/28…", maxLines = 1, softWrap = false) },
                                isError = missingRequired,
                                supportingText = if (softDateTip) {
                                    { Text("Try 'today', 'fri', or YYYY-MM-DD") }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f),
                            )
                            if (parsedDate != null) {
                                OutlinedTextField(
                                    value = timeText,
                                    onValueChange = { raw ->
                                        timeText = raw
                                        val lt = InputParsing.parseForgivingTime(raw)
                                        onUpdateField(def.id, FieldValue.Date(parsedDate, lt))
                                    },
                                    label = { Text("Time", maxLines = 1, softWrap = false) },
                                    placeholder = { Text("2pm, 1430…", maxLines = 1, softWrap = false) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (showDatePicker) {
                        DiemDatePickerDialog(
                            initialDate = parsedDate ?: today,
                            onSelect = { ld ->
                                dateText = ld.toString()
                                onUpdateField(def.id, FieldValue.Date(ld, parsedTime))
                            },
                            onClear = {
                                dateText = ""
                                timeText = ""
                                onUpdateField(def.id, null)
                            },
                            onDismiss = { showDatePicker = false },
                        )
                    }
                    if (showTimePicker && parsedDate != null) {
                        DiemTimePickerDialog(
                            title = "${def.name} time",
                            initialTime = parsedTime ?: LocalTime(9, 0),
                            onSelect = { lt ->
                                timeText = InputParsing.formatTime24(lt)
                                onUpdateField(def.id, FieldValue.Date(parsedDate, lt))
                            },
                            onClear = {
                                timeText = ""
                                onUpdateField(def.id, FieldValue.Date(parsedDate, null))
                            },
                            onDismiss = { showTimePicker = false },
                        )
                    }
                }

                FieldType.DROPDOWN -> {
                    val selectedOpt = (current as? FieldValue.SingleOption)?.optionId
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(displayLabel, style = MaterialTheme.typography.bodyMedium)
                        if (def.options.isEmpty()) {
                            Text(
                                "No options configured yet. Edit this field in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                def.options.forEach { opt ->
                                    FilterChip(
                                        selected = selectedOpt == opt.id,
                                        onClick = {
                                            val next = if (selectedOpt == opt.id) null else opt.id
                                            onUpdateField(def.id, next?.let(FieldValue::SingleOption))
                                        },
                                        label = { Text(opt.label, maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                        }
                        if (missingRequired) {
                            Text("Required field", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                FieldType.LABELS -> {
                    val selectedSet = (current as? FieldValue.MultiOption)?.optionIds.orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(displayLabel, style = MaterialTheme.typography.bodyMedium)
                        if (def.options.isEmpty()) {
                            Text(
                                "No label options configured yet. Edit this field in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                def.options.forEach { opt ->
                                    val active = opt.id in selectedSet
                                    FilterChip(
                                        selected = active,
                                        onClick = {
                                            val next = if (active) selectedSet - opt.id else selectedSet + opt.id
                                            onUpdateField(def.id, if (next.isEmpty()) null else FieldValue.MultiOption(next))
                                        },
                                        label = { Text(opt.label, maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                        }
                        if (missingRequired) {
                            Text("Required field", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                FieldType.FILES -> {
                    val fieldAttachments = allItemAttachments.filter { it.fieldId == def.id }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$displayLabel (${fieldAttachments.size})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = { onPickFileForField(def.id) }) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Attach", maxLines = 1, softWrap = false)
                            }
                        }
                        fieldAttachments.forEach { att ->
                            AttachmentRowCard(
                                attachment = att,
                                onOpen = { onOpenAttachment(att) },
                                onDelete = { onDeleteAttachment(att.id) },
                            )
                        }
                        if (missingRequired && fieldAttachments.isEmpty()) {
                            Text("Required field", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                FieldType.TEXT, FieldType.LONG_TEXT, FieldType.WEBSITE, FieldType.EMAIL, FieldType.PHONE -> {
                    var text by remember(itemId, def.id) {
                        mutableStateOf((current as? FieldValue.Text)?.value.orEmpty())
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { raw ->
                            text = raw
                            onUpdateField(def.id, if (raw.isEmpty()) null else FieldValue.Text(raw))
                        },
                        label = { Text(displayLabel) },
                        placeholder = {
                            val ph = when (def.type) {
                                FieldType.WEBSITE -> "example.com"
                                FieldType.EMAIL -> "name@domain.com"
                                FieldType.PHONE -> "+1 555-0100"
                                else -> ""
                            }
                            if (ph.isNotEmpty()) Text(ph)
                        },
                        // Only show error state when the field is explicitly required; otherwise show a gentle tip
                        isError = missingRequired || (def.required && softWarning != null),
                        supportingText = when {
                            missingRequired -> ({ Text("Required field") })
                            softWarning != null -> ({ Text("Tip: $softWarning") })
                            else -> null
                        },
                        singleLine = def.type != FieldType.LONG_TEXT,
                        minLines = if (def.type == FieldType.LONG_TEXT) 2 else 1,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun formatScaledEditable(scaled: Long, decimals: Int): String {
    if (decimals <= 0) return scaled.toString()
    var divisor = 1L
    repeat(decimals) { divisor *= 10L }
    val sign = if (scaled < 0) "-" else ""
    val absVal = if (scaled < 0) -scaled else scaled
    val whole = absVal / divisor
    val frac = (absVal % divisor).toString().padStart(decimals, '0')
    return "$sign$whole.$frac"
}

@Composable
internal fun AttachmentRowCard(
    attachment: Attachment,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (attachment.source is AttachmentSource.Link) Icons.Rounded.Link else Icons.Rounded.AttachFile,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = when (val src = attachment.source) {
                    is AttachmentSource.Link -> src.url
                    is AttachmentSource.StoredFile -> "${(src.size / 1024L).coerceAtLeast(1L)} KB • ${src.mime}"
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpen) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open attachment", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
            }
        }
    }
}
