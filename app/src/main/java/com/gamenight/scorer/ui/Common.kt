@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Collects a database Flow as Compose state; the Flow is created again only when [key] changes. */
@Composable
fun <T> collect(key: Any?, initial: T, flow: () -> Flow<T>): State<T> {
    val f = remember(key) { flow() }
    return f.collectAsState(initial)
}

/** Black or white, whichever is readable on top of [bg]. */
fun onColorFor(bg: Color): Color = if (bg.luminance() > 0.45f) Color.Black else Color.White

fun formatDate(millis: Long): String =
    SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))

fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))

/** The Material date picker works in UTC; these convert to/from the phone's local date. */
fun localToPickerMillis(local: Long): Long {
    val l = Calendar.getInstance().apply { timeInMillis = local }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun pickerToLocalMillis(utc: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return Calendar.getInstance().apply {
        clear(); set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 12, 0)
    }.timeInMillis
}

/** "Are you sure?" dialog used before every delete. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Dialog with one text box (used to name or rename an event). */
@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, label = { Text(label) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()); onDismiss() }, enabled = text.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A grid of colour circles to pick a team colour. */
@Composable
fun ColorPickerDialog(colors: List<Int>, current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Team colour") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                colors.forEach { c ->
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(Color(c))
                            .border(if (c == current) 4.dp else 1.dp, if (c == current) Color.White else Color.Gray, CircleShape)
                            .clickable { onPick(c); onDismiss() },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** A number box that also lets you type a minus sign with the "±" button (number keyboards often lack "-"). */
@Composable
fun SignedNumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onChange(raw.filterIndexed { i, ch -> ch.isDigit() || (allowNegative && ch == '-' && i == 0) }.take(7))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        trailingIcon = if (allowNegative) {
            { TextButton(onClick = { onChange(if (value.startsWith("-")) value.drop(1) else "-$value") }) { Text("±") } }
        } else null,
        modifier = modifier,
    )
}

/** Text-field colours that stay readable on a coloured team card. */
@Composable
fun fieldColorsOn(fg: Color) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = fg, unfocusedTextColor = fg,
    focusedBorderColor = fg, unfocusedBorderColor = fg.copy(alpha = 0.7f),
    cursorColor = fg, focusedLabelColor = fg, unfocusedLabelColor = fg.copy(alpha = 0.85f),
)

/** A big rounded "pill" the user can tap to choose one option (used for places on team cards). */
@Composable
fun ChoiceChip(text: String, selected: Boolean, fg: Color, bg: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.defaultMinSize(minHeight = 48.dp, minWidth = 64.dp)
            .clip(shape)
            .background(if (selected) fg else Color.Transparent)
            .border(BorderStroke(2.dp, fg), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) bg else fg, fontWeight = FontWeight.Bold)
    }
}

