package com.workoutlog.app.ui

import androidx.compose.foundation.background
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

/**
 * Compact centered input for set values. Keeps its own text while focused so typing is never
 * interrupted by database updates, and selects everything on focus for quick overwrite.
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
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    if (!focused && field.text != value) field = TextFieldValue(value)
    val style = MaterialTheme.typography.titleMedium.copy(
        textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
    )
    BasicTextField(
        value = field,
        onValueChange = {
            field = it
            if (it.text != value) onValueChange(it.text)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(background, RoundedCornerShape(8.dp))
            .onFocusChanged {
                if (it.isFocused && !focused) field = field.copy(selection = TextRange(0, field.text.length))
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
