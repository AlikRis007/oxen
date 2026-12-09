package com.nexo.app

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val ruLocale: Locale = Locale("ru")

fun fmtDate(ms: Long): String = SimpleDateFormat("d MMM yyyy", ruLocale).format(Date(ms))
fun fmtDateTime(ms: Long, withTime: Boolean): String =
    SimpleDateFormat(if (withTime) "d MMM, HH:mm" else "d MMM", ruLocale).format(Date(ms))

fun startOfDay(ms: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = ms
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun hourOf(ms: Long): Int = Calendar.getInstance().also { it.timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)
fun minuteOf(ms: Long): Int = Calendar.getInstance().also { it.timeInMillis = ms }.get(Calendar.MINUTE)

fun String.has(q: String): Boolean = q.isBlank() || contains(q.trim(), ignoreCase = true)

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (true) {
        if (c is Activity) return c
        c = (c as? ContextWrapper)?.baseContext ?: return null
    }
}

val folderIcons = listOf("folder", "home", "garage", "office", "work", "finance", "web", "star")
val folderColors = listOf(
    0xFF2DD4BF, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEF4444,
    0xFF3B82F6, 0xFF22C55E, 0xFFEC4899, 0xFF94A3B8
)

fun iconFor(key: String): ImageVector = when (key) {
    "home" -> Icons.Filled.Home
    "garage" -> Icons.Filled.DirectionsCar
    "office" -> Icons.Filled.Business
    "work" -> Icons.Filled.Work
    "finance" -> Icons.Filled.AccountBalanceWallet
    "web" -> Icons.Filled.Public
    "star" -> Icons.Filled.Star
    else -> Icons.Filled.Folder
}

fun pickDate(ctx: Context, initial: Long?, onPick: (Long) -> Unit) {
    val c = Calendar.getInstance()
    if (initial != null) c.timeInMillis = initial
    DatePickerDialog(
        ctx,
        { _, y, m, d ->
            val cc = Calendar.getInstance()
            cc.clear()
            cc.set(y, m, d)
            onPick(cc.timeInMillis)
        },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

fun pickTime(ctx: Context, h: Int, m: Int, onPick: (Int, Int) -> Unit) {
    TimePickerDialog(ctx, { _, hh, mm -> onPick(hh, mm) }, h, m, true).show()
}

fun copyToClipboard(ctx: Context, label: String, text: String, sensitive: Boolean) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText(label, text)
    if (sensitive && Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
    if (Build.VERSION.SDK_INT < 33) {
        Toast.makeText(ctx, "$label скопирован", Toast.LENGTH_SHORT).show()
    }
    if (sensitive) {
        // авто-очистка буфера через 30 секунд (если там всё ещё скопированный секрет)
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                val cur = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (cur == text && Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip()
            } catch (e: Exception) {
            }
        }, 30_000)
    }
}
