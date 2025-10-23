package com.example.fl_system.ui

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.fl_system.data.Anniversary
import com.example.fl_system.data.DayEntry
import com.example.fl_system.data.Memo
import com.example.fl_system.data.PeriodUnit
import com.example.fl_system.viewmodel.MainViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(date: LocalDate, viewModel: MainViewModel, onBack: () -> Unit) {
    val dayEntry by viewModel.getEntryForDate(date).collectAsState()
    val memos by viewModel.getMemosForDate(date).collectAsState(initial = emptyList())
    val allAnniversaries by viewModel.allAnniversaries.collectAsState()

    val anniversariesOnThisDate = remember(allAnniversaries, date) {
        allAnniversaries.filter { ann ->
            viewModel.getAnniversaryOccurrences(ann, date, date).isNotEmpty()
        }
    }

    var showMemoDialog by remember { mutableStateOf(false) }
    var showAnniversaryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(date.toString()) }) },
        floatingActionButton = {
            if (!date.isBefore(LocalDate.now())) {
                FloatingActionButton(onClick = { showMemoDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "添加备忘录")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                DayEntryEditor(
                    initialEntry = dayEntry,
                    date = date,
                    onSave = { content, isMenstruation ->
                        viewModel.saveDayEntry(date, content, isMenstruation)
                    }
                )
            }
            item {
                Button(onClick = { showAnniversaryDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("设置/查看纪念日")
                }
            }
            item { Text("相关纪念日", style = MaterialTheme.typography.titleMedium) }
            if (anniversariesOnThisDate.isEmpty()) {
                item { Text("今天没有纪念日。") }
            } else {
                items(anniversariesOnThisDate) { anniversary ->
                    AnniversaryItem(
                        anniversary = anniversary,
                        onDelete = { viewModel.deleteAnniversary(anniversary) }
                    )
                }
            }
            item { Text("备忘录列表", style = MaterialTheme.typography.titleMedium) }
            if (memos.isEmpty()) {
                item { Text("今天没有备忘录。") }
            } else {
                items(memos) { memo ->
                    MemoItem(memo = memo, onDelete = { viewModel.deleteMemo(memo) })
                }
            }
        }
    }

    if (showMemoDialog) {
        AddMemoDialog(onDismiss = { showMemoDialog = false }) { text, time ->
            val reminderTime = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            viewModel.addMemo(Memo(date = date, text = text, reminderTime = reminderTime))
            showMemoDialog = false
        }
    }

    if (showAnniversaryDialog) {
        AddAnniversaryDialog(onDismiss = { showAnniversaryDialog = false }) { title, periodValue, periodUnit, color ->
            viewModel.addAnniversary(Anniversary(startDate = date, title = title, periodValue = periodValue, periodUnit = periodUnit, color = color))
            showAnniversaryDialog = false
        }
    }
}

@Composable
fun DayEntryEditor(initialEntry: DayEntry?, date: LocalDate, onSave: (String, Boolean) -> Unit) {
    val context = LocalContext.current
    var content by remember(initialEntry) { mutableStateOf(initialEntry?.content ?: "") }
    var isMenstruation by remember(initialEntry) { mutableStateOf(initialEntry?.isMenstruation ?: false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("记录...") }, modifier = Modifier.fillMaxWidth().height(150.dp))
        if (!date.isAfter(LocalDate.now())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isMenstruation, onCheckedChange = { isMenstruation = it })
                Text("记录为经期")
            }
        }
        Button(onClick = {
            onSave(content, isMenstruation)
            Toast.makeText(context, "记录已保存", Toast.LENGTH_SHORT).show()
        }, modifier = Modifier.align(Alignment.End)) { Text("保存记录") }
    }
}

@Composable
fun MemoItem(memo: Memo, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(memo.text, style = MaterialTheme.typography.bodyLarge)
                val instant = Instant.ofEpochMilli(memo.reminderTime)
                val time = instant.atZone(ZoneId.systemDefault()).toLocalTime()
                Text(time.format(DateTimeFormatter.ofPattern("HH:mm:ss")), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "删除备忘录") }
        }
    }
}

@Composable
fun AnniversaryItem(anniversary: Anniversary, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(anniversary.color)))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = "'${anniversary.title}' (始于 ${anniversary.startDate})", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "删除纪念日")
            }
        }
    }
}

@Composable
fun AddMemoDialog(onDismiss: () -> Unit, onConfirm: (String, LocalTime) -> Unit) {
    var text by remember { mutableStateOf("") }
    var time by remember { mutableStateOf(LocalTime.now()) }
    val context = LocalContext.current
    val timePickerDialog = TimePickerDialog(context, { _, hour, minute -> time = LocalTime.of(hour, minute, 0) }, time.hour, time.minute, true)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("添加新备忘录") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("备忘录内容") })
            Button(onClick = { timePickerDialog.show() }) { Text("选择提醒时间: ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}") }
        }
    }, confirmButton = { Button(onClick = { if (text.isNotBlank()) onConfirm(text, time) }, enabled = text.isNotBlank()) { Text("确认") } }, dismissButton = { Button(onClick = onDismiss) { Text("取消") } })
}

@Composable
fun AddAnniversaryDialog(onDismiss: () -> Unit, onConfirm: (String, Int, PeriodUnit, Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var periodValue by remember { mutableStateOf("1") }
    var periodUnit by remember { mutableStateOf(PeriodUnit.YEAR) }
    val colors = listOf(Color.Blue, Color.Magenta, Color.Yellow, Color.Cyan)
    var selectedColor by remember { mutableStateOf(colors.first().toArgb()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("设置纪念日") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("纪念日名称") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("每隔 ")
                OutlinedTextField(value = periodValue, onValueChange = { if (it.all(Char::isDigit)) periodValue = it }, modifier = Modifier.width(80.dp).padding(horizontal = 8.dp))
                Text(periodUnit.name)
            }
            Text("选择标记颜色:")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.forEach { color ->
                    Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(color).clickable { selectedColor = color.toArgb() }.then(if (selectedColor == color.toArgb()) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier))
                }
            }
        }
    }, confirmButton = { Button(onClick = { onConfirm(title, periodValue.toIntOrNull() ?: 1, periodUnit, selectedColor) }, enabled = title.isNotBlank() && (periodValue.toIntOrNull() ?: 0) > 0) { Text("确认") } }, dismissButton = { Button(onClick = onDismiss) { Text("取消") } })
}