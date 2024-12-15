/*
 * Copyright (c) 2024. Isheanopa Gerald Marembo
 */

package io.diem.app.presentation.locations.planviewer.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum

@Preview(showBackground = true, backgroundColor = 0xFFFFFF)
@Composable
fun Note(
    noteValue: TextFieldValue = TextFieldValue(text = LoremIpsum(50).values.joinToString(" ") { it }),
    edit: Boolean = false,
    focusRequester: FocusRequester = remember { FocusRequester() },
    pushNoteUpdate: () -> Unit = {},
    dismissEditNote: () -> Unit = {},
    requestEditNote: () -> Unit = {},
    modifier: Modifier = Modifier,
    onValueChange: (TextFieldValue) -> Unit = {},
) {
    OutlinedTextField(
        value = noteValue,
        onValueChange = onValueChange,
        textStyle = LocalTextStyle.current,
        modifier = Modifier
            .then(modifier)
            .clickable { if (!edit) requestEditNote() }
            .fillMaxWidth()
            .focusRequester(focusRequester),
        label = if (edit) {
            { Text(text = "Note") }
        } else null,
        singleLine = false,
        readOnly = !edit,
        maxLines = 14,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = {
            pushNoteUpdate()
            dismissEditNote()
        }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = if (edit) Color.Unspecified else Color.Transparent,
            unfocusedBorderColor = Color.Transparent
        )
    )
    SideEffect { focusRequester.requestFocus() }
    BackHandler { dismissEditNote() }
//    if (true) {
//    } else {
//        Column {
////            Note Header
//            Row(
//                modifier = Modifier
//                    .then(modifier)
//                    .fillMaxWidth(),
//                horizontalArrangement = Arrangement.SpaceBetween,
//                verticalAlignment = Alignment.CenterVertically
//            ) {
//                Text(
//                    text = "Note", fontWeight = FontWeight.Medium
//                )
//                ClickableText(modifier = Modifier, text = AnnotatedString(
//                    "edit",
//                    spanStyle = SpanStyle(Color.Blue).copy(textDecoration = TextDecoration.Underline)
//                ), onClick = {
//                    requestEditNote()
//                })
//            }
////                Note
//            Text(text = noteValue.text,
//                modifier = Modifier
//                    .clickable { requestEditNote() }
//                    .heightIn(max = 800.dp)
//                    .fillMaxWidth(),
//                style = LocalTextStyle.current)
//
//        }
//    }
}