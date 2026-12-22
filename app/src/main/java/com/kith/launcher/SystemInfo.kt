package com.kith.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File

class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap)

data class BatteryStatus(val pct: Int, val charging: Boolean)

data class StorageStatus(val usedBytes: Long, val totalBytes: Long) {
    val fraction: Float get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

data class MemoryStatus(val usedBytes: Long, val totalBytes: Long) {
    val fraction: Float get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

@Composable
fun rememberResumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return tick
}

fun isDefaultHome(c: Context): Boolean {
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val r = c.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
    return r?.activityInfo?.packageName == c.packageName
}

fun readBattery(c: Context): BatteryStatus {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return BatteryStatus(0, false)
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val pct = if (level < 0) 0 else (level * 100 / scale).coerceIn(0, 100)
    return BatteryStatus(pct, charging)
}

fun readStorage(): StorageStatus = runCatching {
    val stat = StatFs(Environment.getDataDirectory().path)
    val total = stat.totalBytes
    val avail = stat.availableBytes
    StorageStatus((total - avail).coerceAtLeast(0L), total)
}.getOrDefault(StorageStatus(0L, 1L))

fun readMemory(c: Context): MemoryStatus = runCatching {
    val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    MemoryStatus((mi.totalMem - mi.availMem).coerceAtLeast(0L), mi.totalMem.coerceAtLeast(1L))
}.getOrDefault(MemoryStatus(0L, 1L))

fun formatUptime(): String {
    val totalMins = SystemClock.elapsedRealtime() / 60_000L
    val days = totalMins / 1440L
    val hours = (totalMins % 1440L) / 60L
    val mins = totalMins % 60L
    return when {
        days > 0 -> "${days}d ${hours}h ${mins}m"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

fun formatBytes(b: Long): String = when {
    b < 1024L -> "$b B"
    b < 1_048_576L -> "${b / 1024L} KB"
    b < 1_073_741_824L -> "%.1f MB".format(b / 1_048_576.0)
    else -> "%.1f GB".format(b / 1_073_741_824.0)
}

fun loadApps(c: Context): List<AppEntry> {
    val pm = c.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .distinctBy { it.activityInfo.packageName }
        .mapNotNull { ri ->
            runCatching {
                AppEntry(
                    label = ri.loadLabel(pm).toString(),
                    pkg = ri.activityInfo.packageName,
                    icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap()
                )
            }.getOrNull()
        }
        .sortedBy { it.label.lowercase() }
}

private val EDITABLE_EXTS = setOf(
    "py", "kt", "kts", "java", "js", "ts", "tsx", "jsx",
    "json", "xml", "yaml", "yml", "toml", "md", "txt",
    "sh", "bash", "csv", "log", "html", "css", "sql", "ini", "conf", "cfg"
)

fun isEditableFile(f: File): Boolean =
    f.isFile && f.extension.lowercase() in EDITABLE_EXTS

fun deviceSummary(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
