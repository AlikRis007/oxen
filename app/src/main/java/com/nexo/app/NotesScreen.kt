@file:OptIn(ExperimentalMaterial3Api::class)

package com.nexo.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Composable
fun NoteRow(n: Note, folders: List<Folder>, onClick: () -> Unit) {
    val f = folders.find { it.id == n.folderId }
    val preview = n.text.replace("\n", " ").take(90)
    RowCard(
        title = n.title.ifBlank { "Без названия" },
        subtitle = listOfNotNull(f?.name, preview.ifBlank { null }).joinToString(" · "),
        icon = Icons.Filled.Description,
        tint = f?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary,
        onClick = onClick,
        trailing = { if (n.pinned) Icon(Icons.Filled.PushPin, "Закреплена", tint = MaterialTheme.colorScheme.primary) }
    )
}

@Composable
fun NotesScreen(vm: MainViewModel, nav: NavController) {
    val notes by vm.notes.collectAsState()
    val folders by vm.folders.collectAsState()
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<Long?>(null) }
    val list = notes.filter { (filter == null || it.folderId == filter) && (it.title.has(q) || it.text.has(q)) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header("Заметки", "Всего: ${notes.size}")
            Box(Modifier.padding(horizontal = 16.dp)) { SearchField(q, { q = it }, "Поиск по заметкам") }
            FolderChips(folders, filter) { filter = it }
            if (list.isEmpty()) {
                EmptyHint(if (notes.isEmpty()) "Заметок пока нет.\nНажмите «+», чтобы создать." else "Ничего не найдено")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id }) { n -> NoteRow(n, folders) { nav.navigate("note/${n.id}") } }
                }
            }
        }
        FloatingActionButton(
            onClick = { nav.navigate("note/0") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) { Icon(Icons.Filled.Add, "Новая заметка") }
    }
}

@Composable
fun NoteEditor(vm: MainViewModel, nav: NavController, id: Long) {
    val notes by vm.notes.collectAsState()
    val folders by vm.folders.collectAsState()
    val existing = remember(id) { vm.notes.value.find { it.id == id } }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var text by remember { mutableStateOf(existing?.text ?: "") }
    var folderId by remember { mutableStateOf(existing?.folderId) }
    var pinned by remember { mutableStateOf(existing?.pinned ?: false) }
    var noteId by remember { mutableLongStateOf(id) }
    var confirmDelete by remember { mutableStateOf(false) }
    val createdAt = remember { existing?.created ?: System.currentTimeMillis() }
    val mutex = remember { Mutex() }
    val current = notes.find { it.id == noteId }

    fun persist() {
        if (title.isBlank() && text.isBlank() && noteId == 0L) return
        val snap = Note(title = title.trim(), text = text, folderId = folderId, pinned = pinned, created = createdAt)
        vm.launch { mutex.withLock { noteId = vm.saveNote(snap.copy(id = noteId)) } }
    }

    // Автосохранение через 0,7 с после последнего изменения
    LaunchedEffect(title, text, folderId, pinned) {
        val changed = title != (existing?.title ?: "") || text != (existing?.text ?: "") ||
            folderId != existing?.folderId || pinned != (existing?.pinned ?: false)
        if (changed) {
            delay(700)
            persist()
        }
    }

    BackHandler {
        persist()
        nav.popBackStack()
    }

    Column(Modifier.fillMaxSize()) {
        EditorBar(if (id == 0L) "Новая заметка" else "Заметка", onBack = { persist(); nav.popBackStack() }) {
            IconButton(onClick = { pinned = !pinned }) {
                Icon(
                    Icons.Filled.PushPin, "Закрепить",
                    tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (noteId != 0L) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Удалить") }
            }
            IconButton(onClick = { persist(); nav.popBackStack() }) { Icon(Icons.Filled.Check, "Сохранить") }
        }
        TextField(
            value = title, onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.titleLarge,
            placeholder = { Text("Название") },
            singleLine = true, colors = bareFieldColors()
        )
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            FolderPicker(folders, folderId) { folderId = it }
        }
        TextField(
            value = text, onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().weight(1f),
            placeholder = { Text("Текст заметки") },
            colors = bareFieldColors()
        )
        Text(
            "Создана: ${fmtDateTime(createdAt, true)}" +
                (current?.let { " · Изменена: ${fmtDateTime(it.modified, true)}" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }

    if (confirmDelete) {
        ConfirmDialog("Удалить заметку?", "Это действие нельзя отменить.",
            onConfirm = { vm.deleteNote(noteId); confirmDelete = false; nav.popBackStack() },
            onDismiss = { confirmDelete = false })
    }
}
