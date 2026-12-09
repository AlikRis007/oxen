@file:OptIn(ExperimentalMaterial3Api::class)

package com.nexo.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun FoldersScreen(vm: MainViewModel, nav: NavController) {
    val folders by vm.folders.collectAsState()
    val notes by vm.notes.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val passwords by vm.passwords.collectAsState()
    var q by remember { mutableStateOf("") }
    val list = folders.filter { it.name.has(q) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header("Папки", "Всего: ${folders.size}")
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { SearchField(q, { q = it }, "Поиск по папкам") }
            if (list.isEmpty()) {
                EmptyHint("Папок нет.\nНажмите «+», чтобы создать.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id }) { f ->
                        val sub = "${notes.count { it.folderId == f.id }} заметок · " +
                            "${tasks.count { it.folderId == f.id }} задач · " +
                            "${passwords.count { it.folderId == f.id }} паролей"
                        RowCard(
                            f.name, sub, iconFor(f.icon), Color(f.color),
                            onClick = { nav.navigate("folder/${f.id}") },
                            trailing = {
                                IconButton(onClick = { nav.navigate("folder_edit/${f.id}") }) {
                                    Icon(Icons.Filled.Edit, "Изменить папку")
                                }
                            }
                        )
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { nav.navigate("folder_edit/0") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) { Icon(Icons.Filled.Add, "Новая папка") }
    }
}

@Composable
fun FolderViewScreen(vm: MainViewModel, nav: NavController, id: Long) {
    val folders by vm.folders.collectAsState()
    val notes by vm.notes.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val passwords by vm.passwords.collectAsState()
    val unlocked by vm.unlocked.collectAsState()
    val folder = folders.find { it.id == id }
    val fn = notes.filter { it.folderId == id }
    val ft = tasks.filter { it.folderId == id }
    val fp = passwords.filter { it.folderId == id }

    Column(Modifier.fillMaxSize()) {
        EditorBar(folder?.name ?: "Папка", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate("folder_edit/$id") }) { Icon(Icons.Filled.Edit, "Изменить") }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (fn.isEmpty() && ft.isEmpty() && fp.isEmpty()) {
                item { EmptyHint("В папке пока пусто.\nВыберите эту папку в заметке, задаче или пароле.") }
            }
            if (fn.isNotEmpty()) {
                item { SectionTitle("Заметки") }
                items(fn, key = { "n" + it.id }) { n -> NoteRow(n, folders) { nav.navigate("note/${n.id}") } }
            }
            if (ft.isNotEmpty()) {
                item { SectionTitle("Задачи") }
                items(ft, key = { "t" + it.id }) { t -> TaskRow(t, folders, vm) { nav.navigate("task/${t.id}") } }
            }
            if (fp.isNotEmpty()) {
                item { SectionTitle("Пароли") }
                if (unlocked) {
                    items(fp, key = { "p" + it.id }) { p ->
                        RowCard(p.title, p.login, Icons.Filled.Lock, onClick = { nav.navigate("pass/${p.id}") })
                    }
                } else {
                    item { Text("Записей: ${fp.size}. Разблокируйте хранилище на вкладке «Пароли».", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
fun FolderEditor(vm: MainViewModel, nav: NavController, id: Long) {
    val existing = remember(id) { vm.folders.value.find { it.id == id } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var color by remember { mutableLongStateOf(existing?.color ?: folderColors[0]) }
    var icon by remember { mutableStateOf(existing?.icon ?: "folder") }
    var confirmDelete by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        EditorBar(if (id == 0L) "Новая папка" else "Папка", onBack = { nav.popBackStack() }) {
            if (existing != null) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Удалить") }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Название") }, singleLine = true)
            Text("Цвет", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                folderColors.forEach { c ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                            .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                            .clickable { color = c }
                    )
                }
            }
            Text("Иконка", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                folderIcons.forEach { key ->
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (key == icon) Color(color).copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface)
                            .clickable { icon = key },
                        contentAlignment = Alignment.Center
                    ) { Icon(iconFor(key), null, tint = Color(color)) }
                }
            }
        }
        Button(
            onClick = {
                if (name.isBlank()) {
                    android.widget.Toast.makeText(ctx, "Введите название", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    vm.saveFolder(Folder(id = id, name = name.trim(), color = color, icon = icon))
                    nav.popBackStack()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("Сохранить") }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog("Удалить папку?", "Заметки, задачи и пароли из неё останутся, но окажутся без папки.",
            onConfirm = {
                vm.deleteFolder(existing)
                confirmDelete = false
                if (!nav.popBackStack("folders", false)) nav.popBackStack("home", false)
            },
            onDismiss = { confirmDelete = false })
    }
}
