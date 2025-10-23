package com.example.fl_system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fl_system.R
import com.example.fl_system.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(viewModel: MainViewModel, onDateSelected: (LocalDate) -> Unit) {
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    val monthlyEntries by viewModel.getEntriesForMonth(currentMonth).collectAsState(initial = emptyList())
    val predictedDate by viewModel.predictedPeriodDate.collectAsState()
    val monthlyMemos by viewModel.getMemosForMonth(currentMonth).collectAsState(initial = emptyList())
    val allAnniversaries by viewModel.allAnniversaries.collectAsState()

    Scaffold(
        topBar = {
            val monthDisplayName = currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
            TopAppBar(
                title = {
                    Text(stringResource(R.string.calendar_title_format, currentMonth.year, monthDisplayName))
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(onClick = { currentMonth = currentMonth.minusMonths(1) }) { Text(stringResource(R.string.previous_month)) }
                Button(onClick = { currentMonth = YearMonth.now() }) { Text(stringResource(R.string.this_month)) }
                Button(onClick = { currentMonth = currentMonth.plusMonths(1) }) { Text(stringResource(R.string.next_month)) }
            }

            val daysInMonth = currentMonth.lengthOfMonth()
            val firstDayOfWeek = currentMonth.atDay(1).dayOfWeek.value - 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                items(firstDayOfWeek) {
                    Box(modifier = Modifier.aspectRatio(1f))
                }

                items(daysInMonth) { dayIndex ->
                    val date = currentMonth.atDay(dayIndex + 1)
                    val isToday = date.isEqual(LocalDate.now())
                    val entry = monthlyEntries.find { it.date == date }
                    val isMenstruation = entry?.isMenstruation == true
                    val isPredicted = predictedDate != null && date.isEqual(predictedDate)
                    val hasMemos = monthlyMemos.any { it.date == date }
                    val anniversary = allAnniversaries.find { ann -> viewModel.getAnniversaryOccurrences(ann, date, date).isNotEmpty() }

                    val boxModifier = Modifier
                        .padding(2.dp)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .clickable { onDateSelected(date) }
                        .then(
                            when {
                                isMenstruation -> Modifier.background(Color.Red.copy(alpha = 0.7f))
                                anniversary != null -> Modifier.border(2.dp, Color(anniversary.color), CircleShape)
                                isPredicted -> Modifier.background(Color.Red.copy(alpha = 0.2f))
                                hasMemos -> Modifier.border(2.dp, Color.Green, CircleShape)
                                isToday -> Modifier.border(2.dp, Color.Blue, CircleShape)
                                else -> Modifier
                            }
                        )

                    val textColor = if (isMenstruation) Color.White else LocalContentColor.current
                    val fontWeight = if (isMenstruation || isPredicted || anniversary != null) FontWeight.Bold else FontWeight.Normal

                    Box(
                        modifier = boxModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (dayIndex + 1).toString(),
                            color = textColor,
                            fontWeight = fontWeight
                        )
                    }
                }
            }
        }
    }
}