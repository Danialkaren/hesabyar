package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormat
import java.util.Calendar

/**
 * Clean, native Persian Jalali (Shamsi) calendar date picker dialog.
 * Allows selecting any day, month, or year with full leap-year accuracy.
 */
@Composable
fun JalaliDatePickerDialog(
    title: String,
    initialDateKey: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val initial = remember(initialDateKey) { JalaliCalendar.dateKeyToJalali(initialDateKey) }
    val today = remember { JalaliCalendar.todayJalali() }

    var displayYear by remember { mutableIntStateOf(initial.year) }
    var displayMonth by remember { mutableIntStateOf(initial.month) }
    var selectedYear by remember { mutableIntStateOf(initial.year) }
    var selectedMonth by remember { mutableIntStateOf(initial.month) }
    var selectedDay by remember { mutableIntStateOf(initial.day) }

    val daysInMonth = JalaliCalendar.daysInJalaliMonth(displayYear, displayMonth)
    val firstDayGregKey = JalaliDate(displayYear, displayMonth, 1).toGregorianDateKey()
    val firstWeekdayOffset = remember(firstDayGregKey) {
        val cal = JalaliCalendar.parseDateKeyToCalendar(firstDayGregKey)
        when (cal?.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    val weekdayHeaders = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .testTag("jalali_date_picker_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = JalaliDate(selectedYear, selectedMonth, selectedDay).toPersianFull(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(14.dp))

                // Month & Year navigator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            val (ny, nm) = JalaliCalendar.previousJalaliMonth(displayYear, displayMonth)
                            displayYear = ny
                            displayMonth = nm
                        },
                        modifier = Modifier.testTag("picker_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "ماه قبل"
                        )
                    }

                    Text(
                        text = "${JalaliCalendar.monthName(displayMonth)} ${PersianFormat.toPersianDigits(displayYear)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = {
                            val (ny, nm) = JalaliCalendar.nextJalaliMonth(displayYear, displayMonth)
                            displayYear = ny
                            displayMonth = nm
                        },
                        modifier = Modifier.testTag("picker_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ماه بعد"
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (h in weekdayHeaders) {
                        Text(
                            text = h,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val totalCells = firstWeekdayOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstWeekdayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val isSelected = displayYear == selectedYear &&
                                        displayMonth == selectedMonth &&
                                        dayNum == selectedDay
                                    val isToday = displayYear == today.year &&
                                        displayMonth == today.month &&
                                        dayNum == today.day

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(
                                                        1.5.dp,
                                                        MaterialTheme.colorScheme.secondary,
                                                        CircleShape
                                                    )
                                                } else Modifier
                                            )
                                            .clickable {
                                                selectedYear = displayYear
                                                selectedMonth = displayMonth
                                                selectedDay = dayNum
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = PersianFormat.toPersianDigits(dayNum),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).size(36.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            displayYear = today.year
                            displayMonth = today.month
                            selectedYear = today.year
                            selectedMonth = today.month
                            selectedDay = today.day
                        },
                        modifier = Modifier.testTag("picker_today_button")
                    ) {
                        Text("امروز")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("انصراف")
                        }
                        Button(
                            onClick = {
                                val key = JalaliDate(selectedYear, selectedMonth, selectedDay)
                                    .toGregorianDateKey()
                                onDateSelected(key)
                            },
                            modifier = Modifier.testTag("picker_confirm_button")
                        ) {
                            Text("تأیید")
                        }
                    }
                }
            }
        }
    }
}
