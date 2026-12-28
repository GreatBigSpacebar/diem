package core.diem.lib

import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.FieldOption
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.MAX_ATTACHMENT_BYTES
import core.diem.lib.model.contentHashHex
import core.diem.lib.model.formatFieldValue
import core.diem.lib.model.validateFieldValue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomFieldAndAttachmentTest {

    @Test
    fun allFourteenFieldTypesValidateAndFormatCorrectly() {
        assertEquals(14, FieldType.entries.size)

        val email = CustomFieldDefinition("f_email", "ws", "Email", FieldType.EMAIL)
        assertNull(validateFieldValue(email, FieldValue.Text("team@diem.app")))
        assertNotNull(validateFieldValue(email, FieldValue.Text("not-an-email")))

        val web = CustomFieldDefinition("f_web", "ws", "Site", FieldType.WEBSITE)
        assertNull(validateFieldValue(web, FieldValue.Text("https://diem.app")))
        assertNotNull(validateFieldValue(web, FieldValue.Text("localhost")))

        val phone = CustomFieldDefinition("f_phone", "ws", "Phone", FieldType.PHONE)
        assertNull(validateFieldValue(phone, FieldValue.Text("+1 (555) 123-4567")))
        assertNotNull(validateFieldValue(phone, FieldValue.Text("abc")))

        val money = CustomFieldDefinition("f_money", "ws", "Budget", FieldType.MONEY, decimals = 2, currency = "EUR")
        assertNull(validateFieldValue(money, FieldValue.Number(1250)))
        assertEquals("EUR 12.50", formatFieldValue(money, FieldValue.Number(1250)))

        val rating = CustomFieldDefinition("f_rating", "ws", "Score", FieldType.RATING, maxRating = 5)
        assertNull(validateFieldValue(rating, FieldValue.Number(4)))
        assertNotNull(validateFieldValue(rating, FieldValue.Number(6)))
        assertEquals("4/5", formatFieldValue(rating, FieldValue.Number(4)))

        val progress = CustomFieldDefinition("f_prog", "ws", "Done %", FieldType.PROGRESS)
        assertNull(validateFieldValue(progress, FieldValue.Number(75)))
        assertNotNull(validateFieldValue(progress, FieldValue.Number(101)))
        assertEquals("75%", formatFieldValue(progress, FieldValue.Number(75)))

        val check = CustomFieldDefinition("f_chk", "ws", "Approved", FieldType.CHECKBOX)
        assertNull(validateFieldValue(check, FieldValue.Bool(true)))
        assertEquals("Yes", formatFieldValue(check, FieldValue.Bool(true)))

        val date = CustomFieldDefinition("f_date", "ws", "Target", FieldType.DATE)
        val dv = FieldValue.Date(LocalDate(2026, 12, 28), LocalTime(9, 30))
        assertNull(validateFieldValue(date, dv))
        assertEquals("2026-12-28 09:30", formatFieldValue(date, dv))

        val files = CustomFieldDefinition("f_files", "ws", "Invoice", FieldType.FILES)
        val fv = FieldValue.Files(listOf("att_1", "att_2"))
        assertNull(validateFieldValue(files, fv))
        assertEquals("2 file(s)", formatFieldValue(files, fv))
    }

    @Test
    fun dropdownAndLabelOptionsResolveByIdAcrossRenames() {
        val original = CustomFieldDefinition(
            id = "f_stage",
            workspaceId = "ws",
            name = "Stage",
            type = FieldType.DROPDOWN,
            options = listOf(FieldOption("opt_1", "Draft"), FieldOption("opt_2", "Review")),
        )
        val renamed = original.copy(
            options = listOf(FieldOption("opt_1", "In Progress"), FieldOption("opt_2", "QA")),
        )
        val value = FieldValue.SingleOption("opt_1")
        assertNull(validateFieldValue(renamed, value))
        assertEquals("In Progress", formatFieldValue(renamed, value))
        assertNotNull(validateFieldValue(renamed, FieldValue.SingleOption("opt_missing")))

        val labels = original.copy(type = FieldType.LABELS)
        assertNull(validateFieldValue(labels, FieldValue.MultiOption(setOf("opt_1", "opt_2"))))
        assertNotNull(validateFieldValue(labels, FieldValue.MultiOption(setOf("opt_1", "opt_bad"))))
    }

    @Test
    fun contentHashIsDeterministicAndAttachmentLimitIs25Mb() {
        val payloadA = "hello diem".encodeToByteArray()
        val payloadB = "hello diem!".encodeToByteArray()
        assertEquals(contentHashHex(payloadA), contentHashHex(payloadA))
        assertNotEquals(contentHashHex(payloadA), contentHashHex(payloadB))
        assertTrue(contentHashHex(payloadA).length == 32)
        assertEquals(25L * 1024L * 1024L, MAX_ATTACHMENT_BYTES)
    }
}
