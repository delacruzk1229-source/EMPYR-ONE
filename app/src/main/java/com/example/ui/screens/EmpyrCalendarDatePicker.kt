package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val empyrUtcTimeZone: TimeZone
    get() = TimeZone.getTimeZone("UTC")

fun empyrDateMillis(year: Int, month: Int, day: Int): Long? {
    return runCatching {
        Calendar.getInstance(empyrUtcTimeZone, Locale.US).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            if (get(Calendar.MONTH) != month - 1 || get(Calendar.DAY_OF_MONTH) != day) {
                throw IllegalArgumentException("Invalid calendar date")
            }
        }.timeInMillis
    }.getOrNull()
}

fun empyrFormatDate(dateMillis: Long): String =
    SimpleDateFormat("MMMM d, yyyy", Locale.US).apply {
        timeZone = empyrUtcTimeZone
    }.format(Date(dateMillis))

fun empyrDateParts(dateMillis: Long): Triple<Long, Long, Long> {
    val calendar = Calendar.getInstance(empyrUtcTimeZone, Locale.US).apply {
        timeInMillis = dateMillis
    }
    return Triple(
        (calendar.get(Calendar.MONTH) + 1).toLong(),
        calendar.get(Calendar.DAY_OF_MONTH).toLong(),
        calendar.get(Calendar.YEAR).toLong()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmpyrCalendarDateField(
    value: String,
    initialDateMillis: Long?,
    label: String,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    var showPicker by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("Select a date") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true }
        )
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let(onDateSelected)
                        showPicker = false
                    }
                ) { Text("SELECT") }
            },
            dismissButton = {
                if (onClear != null) {
                    TextButton(
                        onClick = {
                            onClear()
                            showPicker = false
                        }
                    ) { Text("CLEAR") }
                }
                TextButton(onClick = { showPicker = false }) { Text("CANCEL") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
