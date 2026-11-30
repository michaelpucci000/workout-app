package com.workoutlog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * What the field should hold after an edit while "replace on next input" is armed: typing replaces
 * the whole old value, and deleting clears it. Returns null for selection-only changes.
 */
internal fun replaceOnFirstInput(old: String, new: String, wholeSelected: Boolean): String? {
    if (new == old) return null
    // With everything selected the keyboard already replaced it.
    if (wholeSelected) return new
    if (new.length < old.length) return ""
    var p = 0
    while (p < old.length && p < new.length && old[p] == new[p]) p++
    var s = 0
    while (s < old.length - p && s < new.length - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
    return new.substring(p, new.length - s)
}

/**
 * Compact centered input for set values. Tapping it highlights the box and selects the whole
 * value, and the first thing typed replaces it. Keeps its own text while focused so typing is
 * never interrupted by database updates.
 */
@Composable
fun SetValueField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Decimal,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    var focused by remember { mutableStateOf(false) }
    var replacePending by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    if (!focused && field.text != value) field = TextFieldValue(value)
    val style = MaterialTheme.typography.titleMedium.copy(
        textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
    )
    // The tap that focuses the field also places the cursor a moment later, so select all again after it.
    LaunchedEffect(focused) {
        if (focused) {
            delay(60)
            if (replacePending) field = field.copy(selection = TextRange(0, field.text.length))
        }
    }
    BasicTextField(
        value = field,
        onValueChange = { next ->
            val replaced = if (replacePending) replaceOnFirstInput(
                field.text, next.text,
                wholeSelected = field.selection.min == 0 && field.selection.max == field.text.length,
            ) else null
            field = if (replaced != null) {
                replacePending = false
                TextFieldValue(replaced, TextRange(replaced.length))
            } else if (replacePending && next.text == field.text) {
                // Keep everything selected until the first keystroke.
                next.copy(selection = TextRange(0, next.text.length))
            } else if (!focused) {
                // A selection change arriving after focus left must not bring the highlight back.
                next.copy(selection = TextRange(next.text.length))
            } else next
            if (field.text != value) onValueChange(field.text)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(if (focused) MaterialTheme.colorScheme.primaryContainer else background, RoundedCornerShape(8.dp))
            .border(
                2.dp, if (focused) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(8.dp),
            )
            .onFocusChanged {
                if (it.isFocused && !focused) {
                    replacePending = true
                    field = field.copy(selection = TextRange(0, field.text.length))
                }
                if (!it.isFocused && focused) {
                    // Drop the select-all so the highlight doesn't linger on a field that's no longer active.
                    replacePending = false
                    field = field.copy(selection = TextRange(field.text.length))
                }
                focused = it.isFocused
            },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                if (field.text.isEmpty()) Text(placeholder, style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)))
                inner()
            }
        },
    )
}

/** Accepts digits and one decimal point. */
fun cleanDecimal(text: String): String {
    val filtered = text.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
    val first = filtered.indexOf('.')
    return if (first < 0) filtered else filtered.substring(0, first + 1) + filtered.substring(first + 1).replace(".", "")
}

fun cleanInt(text: String) = text.filter { it.isDigit() }.take(5)

fun cleanDuration(text: String) = text.filter { it.isDigit() || it == ':' }.take(8)
