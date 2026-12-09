@file:OptIn(ExperimentalMaterial3Api::class)

package com.nexo.app

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun VaultGate(vm: MainViewModel, onBack: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val unlocked by vm.unlocked.collectAsState()
    if (unlocked) content() else LockScreen(vm, onBack)
}

@Composable
fun LockScreen(vm: MainViewModel, onBack: (() -> Unit)?) {
    val isSet by vm.vaultSet.collectAsState()
    val ctx = LocalContext.current
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            if (isSet) "Хранилище заблокировано" else "Создайте мастер-пароль",
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
        )
        if (!isSet) {
            Text(
                "Минимум 6 символов. Восстановить мастер-пароль невозможно.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            pw, { pw = it; error = null }, Modifier.fillMaxWidth(),
            label = { Text("Мастер-пароль") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        if (!isSet) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                pw2, { pw2 = it; error = null }, Modifier.fillMaxWidth(),
                label = { Text("Повторите пароль") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (isSet) {
                    vm.unlock(pw) { error = "Неверный пароль" }
                } else if (pw.length < 6) {
                    error = "Минимум 6 символов"
                } else if (pw != pw2) {
                    error = "Пароли не совпадают"
                } else {
                    vm.setMaster(pw)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isSet) "Разблокировать" else "Создать") }
        if (isSet && biometricAvailable(ctx)) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    (ctx.findActivity() as? FragmentActivity)?.let { act -> showBiometric(act) { vm.unlockBiometric() } }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                Text("Разблокировать биометрией")
            }
        }
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("Назад") }
        }
    }
}

@Composable
fun PasswordCard(
    p: PasswordEntry, folders: List<Folder>, revealed: Boolean,
    onToggle: () -> Unit, onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val f = folders.find { it.id == p.folderId }
    val plain = if (revealed) runCatching { Crypto.decrypt(p.secret) }.getOrDefault("Ошибка расшифровки") else null
    Card(
        onClick = onClick, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Lock, null,
                    tint = f?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        listOfNotNull(p.login.ifBlank { null }, f?.name).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
                IconButton(onClick = onToggle) {
                    Icon(if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Показать пароль")
                }
                IconButton(onClick = { copyToClipboard(ctx, "Логин", p.login, false) }) {
                    Icon(Icons.Filled.Person, "Копировать логин")
                }
                IconButton(onClick = {
                    runCatching { Crypto.decrypt(p.secret) }
                        .onSuccess { copyToClipboard(ctx, "Пароль", it, true) }
                        .onFailure { Toast.makeText(ctx, "Не удалось расшифровать", Toast.LENGTH_SHORT).show() }
                }) { Icon(Icons.Filled.ContentCopy, "Копировать пароль") }
            }
            Text(
                plain ?: "••••••••••",
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 36.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun PasswordsScreen(vm: MainViewModel, nav: NavController) {
    VaultGate(vm) {
        val items by vm.passwords.collectAsState()
        val folders by vm.folders.collectAsState()
        var q by remember { mutableStateOf("") }
        var filter by remember { mutableStateOf<Long?>(null) }
        var revealedId by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(revealedId) {
            if (revealedId != null) {
                delay(10_000)
                revealedId = null // пароль автоматически скрывается через 10 секунд
            }
        }
        val list = items.filter { (filter == null || it.folderId == filter) && (it.title.has(q) || it.login.has(q)) }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Header("Пароли", "Записей: ${items.size}") {
                    IconButton(onClick = { vm.lock() }) { Icon(Icons.Filled.LockOpen, "Заблокировать") }
                }
                Box(Modifier.padding(horizontal = 16.dp)) { SearchField(q, { q = it }, "Поиск по названию") }
                FolderChips(folders, filter) { filter = it }
                if (list.isEmpty()) {
                    EmptyHint(if (items.isEmpty()) "Записей пока нет.\nНажмите «+», чтобы добавить." else "Ничего не найдено")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { p ->
                            PasswordCard(
                                p, folders, revealedId == p.id,
                                onToggle = { revealedId = if (revealedId == p.id) null else p.id },
                                onClick = { nav.navigate("pass/${p.id}") }
                            )
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = { nav.navigate("pass/0") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Filled.Add, "Новая запись") }
        }
    }
}

@Composable
fun PasswordEditor(vm: MainViewModel, nav: NavController, id: Long) {
    VaultGate(vm, onBack = { nav.popBackStack() }) { PasswordEditorBody(vm, nav, id) }
}

@Composable
fun PasswordEditorBody(vm: MainViewModel, nav: NavController, id: Long) {
    val ctx = LocalContext.current
    val folders by vm.folders.collectAsState()
    val existing = remember(id) { vm.passwords.value.find { it.id == id } }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var login by remember { mutableStateOf(existing?.login ?: "") }
    var secret by remember {
        mutableStateOf(existing?.let { runCatching { Crypto.decrypt(it.secret) }.getOrDefault("") } ?: "")
    }
    var url by remember { mutableStateOf(existing?.url ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var folderId by remember { mutableStateOf(existing?.folderId) }
    var show by remember { mutableStateOf(false) }
    var genLen by remember { mutableIntStateOf(16) }
    var genSymbols by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        EditorBar(if (id == 0L) "Новая запись" else "Запись", onBack = { nav.popBackStack() }) {
            if (id != 0L) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Удалить") }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Название") }, singleLine = true)
            OutlinedTextField(login, { login = it }, Modifier.fillMaxWidth(), label = { Text("Логин") }, singleLine = true)
            OutlinedTextField(
                secret, { secret = it }, Modifier.fillMaxWidth(),
                label = { Text("Пароль") }, singleLine = true,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { show = !show }) {
                        Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Показать")
                    }
                }
            )
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Генератор пароля: $genLen симв.", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = genLen.toFloat(), onValueChange = { genLen = it.roundToInt() },
                        valueRange = 8f..32f
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = genSymbols, onCheckedChange = { genSymbols = it })
                        Text("Спецсимволы", Modifier.weight(1f))
                        Button(onClick = { secret = generatePassword(genLen, genSymbols); show = true }) {
                            Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Создать")
                        }
                    }
                }
            }
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("URL") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(desc, { desc = it }, Modifier.fillMaxWidth(), label = { Text("Описание") }, minLines = 2)
            Text("Папка", style = MaterialTheme.typography.labelLarge)
            FolderPicker(folders, folderId) { folderId = it }
        }
        Button(
            onClick = {
                if (title.isBlank() || secret.isEmpty()) {
                    Toast.makeText(ctx, "Заполните название и пароль", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                vm.savePassword(
                    PasswordEntry(
                        id = id, title = title.trim(), login = login.trim(), url = url.trim(),
                        description = desc.trim(), folderId = folderId
                    ),
                    secret
                )
                nav.popBackStack()
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("Сохранить") }
    }

    if (confirmDelete) {
        ConfirmDialog("Удалить запись?", "Пароль будет удалён без возможности восстановления.",
            onConfirm = { vm.deletePassword(id); confirmDelete = false; nav.popBackStack() },
            onDismiss = { confirmDelete = false })
    }
}
