package com.nexo.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long = 0xFF2DD4BF,
    val icon: String = "folder"
)

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val text: String = "",
    val folderId: Long? = null,
    val pinned: Boolean = false,
    val created: Long = System.currentTimeMillis(),
    val modified: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val description: String = "",
    val dueAt: Long? = null,
    val hasTime: Boolean = false,
    val priority: Int = 1, // 0 низкий, 1 обычный, 2 высокий
    val done: Boolean = false,
    val folderId: Long? = null,
    val remind: Boolean = false,
    val created: Long = System.currentTimeMillis()
)

@Entity(tableName = "passwords")
data class PasswordEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val login: String = "",
    val secret: String = "", // всегда зашифрован (AES-GCM, ключ в Android Keystore)
    val url: String = "",
    val description: String = "",
    val folderId: Long? = null,
    val modified: Long = System.currentTimeMillis()
)

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun all(): Flow<List<Folder>>
    @Insert
    suspend fun insert(f: Folder): Long
    @Update
    suspend fun update(f: Folder)
    @Delete
    suspend fun delete(f: Folder)
    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :id")
    suspend fun clearNotes(id: Long)
    @Query("UPDATE tasks SET folderId = NULL WHERE folderId = :id")
    suspend fun clearTasks(id: Long)
    @Query("UPDATE passwords SET folderId = NULL WHERE folderId = :id")
    suspend fun clearPasswords(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, modified DESC")
    fun all(): Flow<List<Note>>
    @Insert
    suspend fun insert(n: Note): Long
    @Update
    suspend fun update(n: Note)
    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY done ASC, CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, priority DESC")
    fun all(): Flow<List<Task>>
    @Insert
    suspend fun insert(t: Task): Long
    @Update
    suspend fun update(t: Task)
    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)
    @Query("SELECT * FROM tasks WHERE remind = 1 AND done = 0 AND dueAt IS NOT NULL AND dueAt > :now")
    suspend fun pendingReminders(now: Long): List<Task>
}

@Dao
interface PasswordDao {
    @Query("SELECT * FROM passwords ORDER BY title COLLATE NOCASE")
    fun all(): Flow<List<PasswordEntry>>
    @Insert
    suspend fun insert(p: PasswordEntry): Long
    @Update
    suspend fun update(p: PasswordEntry)
    @Query("DELETE FROM passwords WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [Folder::class, Note::class, Task::class, PasswordEntry::class],
    version = 1,
    exportSchema = false
)
abstract class NexoDb : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun noteDao(): NoteDao
    abstract fun taskDao(): TaskDao
    abstract fun passwordDao(): PasswordDao

    companion object {
        @Volatile private var inst: NexoDb? = null
        fun get(ctx: Context): NexoDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, NexoDb::class.java, "nexo.db")
                .build().also { inst = it }
        }
    }
}
