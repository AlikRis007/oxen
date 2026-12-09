package com.nexo.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app.applicationContext
    private val db = NexoDb.get(ctx)
    private val prefs = ctx.getSharedPreferences("nexo", Context.MODE_PRIVATE)
    private val vault = VaultAuth(ctx)

    val folders: StateFlow<List<Folder>> =
        db.folderDao().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notes: StateFlow<List<Note>> =
        db.noteDao().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tasks: StateFlow<List<Task>> =
        db.taskDao().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val passwords: StateFlow<List<PasswordEntry>> =
        db.passwordDao().all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _dark = MutableStateFlow(prefs.getBoolean("dark", true))
    val dark: StateFlow<Boolean> = _dark.asStateFlow()
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()
    private val _vaultSet = MutableStateFlow(vault.isSet())
    val vaultSet: StateFlow<Boolean> = _vaultSet.asStateFlow()

    init {
        if (!prefs.getBoolean("seeded", false)) {
            viewModelScope.launch(Dispatchers.IO) {
                val d = db.folderDao()
                listOf(
                    Triple("Дом", "home", 0xFF2DD4BF),
                    Triple("Гараж", "garage", 0xFFF59E0B),
                    Triple("Офис", "office", 0xFF3B82F6),
                    Triple("Работа", "work", 0xFF8B5CF6),
                    Triple("Финансы", "finance", 0xFF22C55E),
                    Triple("Интернет", "web", 0xFFEC4899)
                ).forEach { d.insert(Folder(name = it.first, icon = it.second, color = it.third)) }
                prefs.edit().putBoolean("seeded", true).apply()
            }
        }
    }

    fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun toggleTheme() {
        _dark.value = !_dark.value
        prefs.edit().putBoolean("dark", _dark.value).apply()
    }

    // ---------- Папки ----------
    fun saveFolder(f: Folder) {
        viewModelScope.launch(Dispatchers.IO) {
            if (f.id == 0L) db.folderDao().insert(f) else db.folderDao().update(f)
        }
    }

    fun deleteFolder(f: Folder) {
        viewModelScope.launch(Dispatchers.IO) {
            db.withTransaction {
                db.folderDao().clearNotes(f.id)
                db.folderDao().clearTasks(f.id)
                db.folderDao().clearPasswords(f.id)
                db.folderDao().delete(f)
            }
        }
    }

    // ---------- Заметки ----------
    suspend fun saveNote(n: Note): Long = withContext(Dispatchers.IO) {
        val m = n.copy(modified = System.currentTimeMillis())
        if (m.id == 0L) db.noteDao().insert(m) else {
            db.noteDao().update(m)
            m.id
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { db.noteDao().deleteById(id) }
    }

    // ---------- Задачи ----------
    fun saveTask(t: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = if (t.id == 0L) db.taskDao().insert(t) else {
                db.taskDao().update(t)
                t.id
            }
            Reminders.schedule(ctx, t.copy(id = id))
        }
    }

    fun toggleTask(t: Task) {
        viewModelScope.launch(Dispatchers.IO) {
            val n = t.copy(done = !t.done)
            db.taskDao().update(n)
            Reminders.schedule(ctx, n)
        }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.taskDao().deleteById(id)
            Reminders.cancel(ctx, id)
        }
    }

    // ---------- Пароли ----------
    fun savePassword(p: PasswordEntry, plain: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val m = p.copy(secret = Crypto.encrypt(plain), modified = System.currentTimeMillis())
            if (m.id == 0L) db.passwordDao().insert(m) else db.passwordDao().update(m)
        }
    }

    fun deletePassword(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { db.passwordDao().deleteById(id) }
    }

    // ---------- Хранилище ----------
    fun setMaster(pw: String) {
        viewModelScope.launch(Dispatchers.Default) {
            vault.set(pw)
            _vaultSet.value = true
            _unlocked.value = true
        }
    }

    /** onFail вызывается в главном потоке. */
    fun unlock(pw: String, onFail: () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            if (vault.verify(pw)) {
                _unlocked.value = true
            } else {
                delay(1000)
                withContext(Dispatchers.Main) { onFail() }
            }
        }
    }

    fun unlockBiometric() {
        if (vault.isSet()) _unlocked.value = true
    }

    fun lock() {
        _unlocked.value = false
    }
}
