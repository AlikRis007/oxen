@file:OptIn(ExperimentalMaterial3Api::class)

package com.nexo.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun QuickAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, nav: NavController) {
    val notes by vm.notes.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val folders by vm.folders.collectAsState()
    val passwords by vm.passwords.collectAsState()
    val unlocked by vm.unlocked.collectAsState()
    val dark by vm.dark.collectAsState()
    var q by remember { mutableStateOf("") }

    val now = System.currentTimeMillis()
    val endOfToday = startOfDay(now) + 24L * 3600 * 1000
    val todayTasks = tasks.filter { t -> !t.done && t.dueAt != null && t.dueAt < endOfToday }
    val reminders = tasks.filter { t -> t.remind && !t.done && t.dueAt != null && t.dueAt >= now }
        .sortedBy { it.dueAt }.take(3)
    val recent = notes.sortedByDescending { it.modified }.take(3)
    val dateText = remember {
        SimpleDateFormat("EEEE, d MMMM", ruLocale).format(Date()).replaceFirstChar { it.uppercase() }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "NEXO", style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 3.sp
                    )
                    Text(dateText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { vm.toggleTheme() }) {
                    Icon(if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Тема")
                }
            }
        }
        item { SearchField(q, { q = it }, "Поиск по заметкам, задачам, папкам, паролям") }

        if (q.isNotBlank()) {
            val rn = notes.filter { it.title.has(q) || it.text.has(q) }
            val rt = tasks.filter { it.title.has(q) }
            val rf = folders.filter { it.name.has(q) }
            val rp = if (unlocked) passwords.filter { it.title.has(q) } else emptyList()
            if (rn.isEmpty() && rt.isEmpty() && rf.isEmpty() && rp.isEmpty()) {
                item { EmptyHint("Ничего не найдено") }
            }
            if (rn.isNotEmpty()) {
                item { SectionTitle("Заметки") }
                items(rn, key = { "n" + it.id }) { n -> NoteRow(n, folders) { nav.navigate("note/${n.id}") } }
            }
            if (rt.isNotEmpty()) {
                item { SectionTitle("Задачи") }
                items(rt, key = { "t" + it.id }) { t -> TaskRow(t, folders, vm) { nav.navigate("task/${t.id}") } }
            }
            if (rf.isNotEmpty()) {
                item { SectionTitle("Папки") }
                items(rf, key = { "f" + it.id }) { f ->
                    RowCard(f.name, null, iconFor(f.icon), Color(f.color), onClick = { nav.navigate("folder/${f.id}") })
                }
            }
            if (rp.isNotEmpty()) {
                item { SectionTitle("Пароли") }
                items(rp, key = { "p" + it.id }) { p ->
                    RowCard(p.title, p.login, Icons.Filled.Lock, onClick = { nav.navigate("pass/${p.id}") })
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("Новая заметка", Icons.Filled.NoteAdd, Modifier.weight(1f)) { nav.navigate("note/0") }
                    QuickAction("Новая задача", Icons.Filled.AddTask, Modifier.weight(1f)) { nav.navigate("task/0") }
                    QuickAction("Новый пароль", Icons.Filled.VpnKey, Modifier.weight(1f)) { nav.navigate("pass/0") }
                    QuickAction("Новая папка", Icons.Filled.CreateNewFolder, Modifier.weight(1f)) { nav.navigate("folder_edit/0") }
                }
            }
            item { SectionTitle("Задачи на сегодня") }
            if (todayTasks.isEmpty()) item { Text("На сегодня задач нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(todayTasks, key = { "tt" + it.id }) { t -> TaskRow(t, folders, vm) { nav.navigate("task/${t.id}") } }

            item { SectionTitle("Ближайшие напоминания") }
            if (reminders.isEmpty()) item { Text("Напоминаний нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(reminders, key = { "r" + it.id }) { t ->
                RowCard(
                    t.title, t.dueAt?.let { fmtDateTime(it, t.hasTime) }, Icons.Filled.Notifications,
                    onClick = { nav.navigate("task/${t.id}") }
                )
            }

            item { SectionTitle("Последние заметки") }
            if (recent.isEmpty()) item { Text("Заметок пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(recent, key = { "rn" + it.id }) { n -> NoteRow(n, folders) { nav.navigate("note/${n.id}") } }

            item { SectionTitle("Папки") }
            if (folders.isEmpty()) item { Text("Папок пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(folders, key = { "hf" + it.id }) { f ->
                RowCard(f.name, null, iconFor(f.icon), Color(f.color), onClick = { nav.navigate("folder/${f.id}") })
            }
        }
    }
}
