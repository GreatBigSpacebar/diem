package core.diem.lib.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class FieldType {
    TEXT,
    LONG_TEXT,
    WEBSITE,
    EMAIL,
    PHONE,
    NUMBER,
    MONEY,
    RATING,
    PROGRESS,
    CHECKBOX,
    DATE,
    DROPDOWN,
    LABELS,
    FILES,
}

@Serializable
data class FieldOption(
    val id: OptionId,
    val label: String,
    val colorHex: Long = 0xFF6E7781,
)

@Serializable
data class CustomFieldDefinition(
    val id: FieldId,
    val workspaceId: WorkspaceId,
    val name: String,
    val type: FieldType,
    val appliesTo: Set<ItemType> = setOf(ItemType.TASK, ItemType.EVENT, ItemType.WINDOW),
    val decimals: Int = 0,
    val currency: String = "USD",
    val maxRating: Int = 5,
    val options: List<FieldOption> = emptyList(),
    val required: Boolean = false,
)

@Serializable
sealed interface FieldValue {
    @Serializable
    @SerialName("text")
    data class Text(val value: String) : FieldValue

    /** Scaled whole number (e.g., value = 1250 with decimals = 2 represents 12.50). */
    @Serializable
    @SerialName("number")
    data class Number(val scaledValue: Long) : FieldValue

    @Serializable
    @SerialName("bool")
    data class Bool(val value: Boolean) : FieldValue

    @Serializable
    @SerialName("date")
    data class Date(
        @Serializable(with = LocalDateIsoSerializer::class) val date: LocalDate,
        @Serializable(with = LocalTimeIsoSerializer::class) val time: LocalTime? = null,
    ) : FieldValue

    @Serializable
    @SerialName("option")
    data class SingleOption(val optionId: OptionId?) : FieldValue

    @Serializable
    @SerialName("options")
    data class MultiOption(val optionIds: Set<OptionId>) : FieldValue

    @Serializable
    @SerialName("files")
    data class Files(val attachmentIds: List<AttachmentId>) : FieldValue
}

fun validateFieldValue(def: CustomFieldDefinition, value: FieldValue): String? = when (def.type) {
    FieldType.TEXT, FieldType.LONG_TEXT -> null
    FieldType.WEBSITE -> {
        val text = (value as? FieldValue.Text)?.value?.trim().orEmpty()
        if (text.isEmpty() || text.startsWith("http://") || text.startsWith("https://") || text.contains('.')) null
        else "Enter a valid website URL"
    }
    FieldType.EMAIL -> {
        val text = (value as? FieldValue.Text)?.value?.trim().orEmpty()
        if (text.isEmpty() || Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(text)) null
        else "Enter a valid email address"
    }
    FieldType.PHONE -> {
        val text = (value as? FieldValue.Text)?.value?.trim().orEmpty()
        if (text.isEmpty() || Regex("^[+0-9()\\-\\s]{5,25}$").matches(text)) null
        else "Enter a valid phone number"
    }
    FieldType.NUMBER, FieldType.MONEY -> if (value is FieldValue.Number) null else "Expected a number"
    FieldType.RATING -> {
        val n = (value as? FieldValue.Number)?.scaledValue
        if (n != null && n in 0..def.maxRating) null else "Rating must be between 0 and ${def.maxRating}"
    }
    FieldType.PROGRESS -> {
        val n = (value as? FieldValue.Number)?.scaledValue
        if (n != null && n in 0..100) null else "Progress must be between 0 and 100"
    }
    FieldType.CHECKBOX -> if (value is FieldValue.Bool) null else "Expected true or false"
    FieldType.DATE -> if (value is FieldValue.Date) null else "Expected a date"
    FieldType.DROPDOWN -> {
        val id = (value as? FieldValue.SingleOption)?.optionId
        if (id == null || def.options.any { it.id == id }) null else "Unknown option"
    }
    FieldType.LABELS -> {
        val ids = (value as? FieldValue.MultiOption)?.optionIds ?: return "Expected option list"
        if (ids.all { id -> def.options.any { it.id == id } }) null else "Unknown label option"
    }
    FieldType.FILES -> if (value is FieldValue.Files) null else "Expected attachment IDs"
}

fun formatFieldValue(def: CustomFieldDefinition, value: FieldValue?): String {
    if (value == null) return ""
    return when (value) {
        is FieldValue.Text -> value.value
        is FieldValue.Number -> when (def.type) {
            FieldType.MONEY -> "${def.currency} ${formatScaled(value.scaledValue, def.decimals)}"
            FieldType.RATING -> "${value.scaledValue}/${def.maxRating}"
            FieldType.PROGRESS -> "${value.scaledValue}%"
            else -> formatScaled(value.scaledValue, def.decimals)
        }
        is FieldValue.Bool -> if (value.value) "Yes" else "No"
        is FieldValue.Date -> if (value.time != null) "${value.date} ${value.time.hour.toString().padStart(2, '0')}:${value.time.minute.toString().padStart(2, '0')}" else value.date.toString()
        is FieldValue.SingleOption -> def.options.firstOrNull { it.id == value.optionId }?.label.orEmpty()
        is FieldValue.MultiOption -> value.optionIds.mapNotNull { id -> def.options.firstOrNull { it.id == id }?.label }.joinToString(", ")
        is FieldValue.Files -> if (value.attachmentIds.isEmpty()) "" else "${value.attachmentIds.size} file(s)"
    }
}

private fun formatScaled(scaled: Long, decimals: Int): String {
    if (decimals <= 0) return scaled.toString()
    var divisor = 1L
    repeat(decimals) { divisor *= 10L }
    val sign = if (scaled < 0) "-" else ""
    val absVal = if (scaled < 0) -scaled else scaled
    val whole = absVal / divisor
    val frac = (absVal % divisor).toString().padStart(decimals, '0')
    return "$sign$whole.$frac"
}
