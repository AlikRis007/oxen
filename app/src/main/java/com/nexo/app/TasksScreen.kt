@file:OptIn(ExperimentalMaterial3Api::class)

package com.nexo.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.util.Calendar

@Composable
fun TaskRow(t: Task, folders: List<Folder>, vm: MainViewModel, onClick: () -> Unit) {
    val pc = when (t.priority) {
        2 -> Color(0xFFEF4444)
        0 -> Color(0xFF94A3B8)
        else -> Color(0xFFF59E0B)
    }
    val f = folders.find { it.id == t.folderId }
    val overdue = !t.done && t.dueAt != null && t.dueAt < System.currentTimeMillis()
    Card(
        onClick = onClick, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = t.done, onCheckedChange = { vm.toggleTask(t) })
            Column(Modifier.weight(1f)) {
                Text(
                    t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                    textDecoration = if (t.done) TextDecoration.LineThrough else null
                )
                val sub = listOfNotNull(t.dueAt?.let { fmtDateTime(it, t.hasTime) }, f?.name).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        sub, style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (t.remind) {
                Icon(Icons.Filled.Notifications, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
            }
            Box(Modifier.size(10.dp).clip(CircleShape).background(pc))
        }
    }
}

@Composable
fun TasksScreen(vm: MainViewModel, nav: NavController) {
    val tasks by vm.tasks.collectAsState()
    val folders by vm.folders.collectAsState()
    var q by remember { mutableStateOf("") }
    var showDone by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<Long?>(null) }
    val list = tasks.filter {
        it.done == showDone && (filter == null || it.folderId == filter) && (it.title.has(q) || it.description.has(q))
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header("Задачи", "Активных: ${tasks.count { !it.done }}")
            Box(Modifier.padding(horizontal = 16.dp)) { SearchField(q, { q = it }, "Поиск по задачам") }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showDone, onClick = { showDone = false }, label = { Text("Активные") })
                FilterChip(selected = showDone, onClick = { showDone = true }, label = { Text("Выполненные") })
            }
            FolderChips(folders, filter) { filter = it }
            if (list.isEmpty()) {
                EmptyHint(if (showDone) "Выполненных задач нет" else "Задач нет.\nНажмите «+», чтобы создать.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id }) { t -> TaskRow(t, folders, vm) { nav.navigate("task/${t.id}") } }
                }
            }
        }
        FloatingActionButton(
            onClick = { nav.navigate("task/0") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) { Icon(Icons.Filled.Add, "Новая задача") }
    }
}

@Composable
fun TaskEditor(vm: MainViewModel, nav: NavController, id: Long) {
    val ctx = LocalContext.current
    val folders by vm.folders.collectAsState()
    val existing = remember(id) { vm.tasks.value.find { it.id == id } }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var date by remember { mutableStateOf(existing?.dueAt?.let { startOfDay(it) }) }
    var hour by remember { mutableStateOf(existing?.takeIf { it.hasTime }?.dueAt?.let { hourOf(it) }) }
    var minute by remember { mutableStateOf(existing?.takeIf { it.hasTime }?.dueAt?.let { minuteOf(it) }) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 1) }
    var folderId by remember { mutableStateOf(existing?.folderId) }
    var remind by remember { mutableStateOf(existing?.remind ?: false) }
    var done by remember { mutableStateOf(existing?.done ?: false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        EditorBar(if (id == 0L) "Новая задача" else "Задача", onBack = { nav.popBackStack() }) {
            if (id != 0L) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Удалить") }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Название") }, singleLine = true)
            OutlinedTextField(desc, { desc = it }, Modifier.fillMaxWidth(), label = { Text("Описание") }, minLines = 3)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickDate(ctx, date) { date = it } }) {
                    Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(date?.let { fmtDate(it) } ?: "Дата")
                }
                OutlinedButton(
                    enabled = date != null,
                    onClick = { pickTime(ctx, hour ?: 9, minute ?: 0) { h, m -> hour = h; minute = m } }
                ) {
                    Icon(Icons.Filled.Schedule, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hour != null) String.format("%02d:%02d", hour ?: 0, minute ?: 0) else "Время")
                }
                if (date != null) {
                    IconButton(onClick = { date = null; hour = null; minute = null; remind = false }) {
                        Icon(Icons.Filled.Close, "Убрать дату")
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Напоминание")
                    Text(
                        if (date == null) "Сначала выберите дату" else if (hour == null) "Сработает в 09:00" else "Сработает в указанное время",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = remind, onCheckedChange = { remind = it }, enabled = date != null)
            }

            Text("Приоритет", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Низкий", 1 to "Обычный", 2 to "Высокий").forEach { (v, label) ->
                    FilterChip(selected = priority == v, onClick = { priority = v }, label = { Text(label) })
                }
            }
            Text("Папка", style = MaterialTheme.typography.labelLarge)
            FolderPicker(folders, folderId) { folderId = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = done, onCheckedChange = { done = it })
                Text("Выполнено")
            }
        }
        Button(
            onClick = {
                if (title.isBlank()) {
                    Toast.makeText(ctx, "Введите название", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val dueAt = date?.let {
                    val c = Calendar.getInstance()
                    c.timeInMillis = it
                    c.set(Calendar.HOUR_OF_DAY, hour ?: 9)
                    c.set(Calendar.MINUTE, minute ?: 0)
                    c.timeInMillis
                }
                val t = Task(
                    id = id, title = title.trim(), description = desc.trim(), dueAt = dueAt,
                    hasTime = hour != null, priority = priority, done = done, folderId = folderId,
                    remind = remind && dueAt != null,
                    created = existing?.created ?: System.currentTimeMillis()
                )
                vm.saveTask(t)
                nav.popBackStack()
                if (t.remind && !done && !Reminders.canExact(ctx)) Reminders.askExactAlarm(ctx)
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("Сохранить") }
    }

    if (confirmDelete) {
        ConfirmDialog("Удалить задачу?", "Это действие нельзя отменить.",
            onConfirm = { vm.deleteTask(id); confirmDelete = false; nav.popBackStack() },
            onDismiss = { confirmDelete = false })
    }
}
