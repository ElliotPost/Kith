package com.kith.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val WBg = Color(0xFFF3F3F3)
private val WAccent = Color(0xFF0078D4)
private val WText = Color(0xFF1B1B1B)
private val WSub = Color(0xFF616161)
private val WLine = Color(0x1F000000)

fun hasFileAccess(c: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(c, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

private fun humanSize(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1048576 -> "${b / 1024} KB"
    b < 1073741824 -> "${b / 1048576} MB"
    else -> "%.1f GB".format(b / 1073741824.0)
}

private fun iconFor(f: File): String {
    if (f.isDirectory) return "📁"
    return when (f.extension.lowercase()) {
        "py" -> "🐍"
        "png", "jpg", "jpeg", "gif", "webp" -> "🖼️"
        "mp4", "mkv", "mov" -> "🎞️"
        "mp3", "wav", "flac" -> "🎵"
        "zip", "rar", "7z" -> "🗜️"
        else -> "📄"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RootfileApp(onClose: () -> Unit, onOpenPy: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    var refresh by remember { mutableIntStateOf(0) }
    val root = remember { Environment.getExternalStorageDirectory() }
    var cur by remember { mutableStateOf(root) }
    val granted = remember(tick, refresh) { hasFileAccess(ctx) }
    var newFolder by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<File?>(null) }
    var mode by remember { mutableStateOf("menu") }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }

    val files = remember(cur, refresh, granted) {
        (cur.listFiles()?.toList() ?: emptyList())
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }
    val canUp = cur.path != root.path && cur.path != ctx.filesDir.path
    fun up() { if (canUp) cur.parentFile?.let { cur = it } }
    fun grant() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            } catch (e: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            permLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }

    Column(
        Modifier.fillMaxSize().padding(10.dp)
            .clip(RoundedCornerShape(10.dp)).background(WBg)
            .border(1.dp, WLine, RoundedCornerShape(10.dp))
    ) {
        // Title bar
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("📁", modifier = Modifier.padding(start = 12.dp), fontSize = 14.sp)
            Text("Rootfile", color = WText, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            Spacer(Modifier.weight(1f))
            listOf("—", "☐", "✕").forEach { g ->
                Box(
                    Modifier.width(46.dp).fillMaxHeight().clickable(enabled = g != "☐") { onClose() },
                    contentAlignment = Alignment.Center
                ) { Text(g, color = WText, fontSize = 12.sp) }
            }
        }
        // Toolbar
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clickable { up() }, contentAlignment = Alignment.Center) {
                Text("←", color = if (canUp) WText else Color(0x55000000), fontSize = 16.sp)
            }
            val crumbs = cur.path.removePrefix(root.path).split("/").filter { it.isNotEmpty() }
            Box(
                Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)
                    .border(1.dp, WLine, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text((listOf("This phone") + crumbs).joinToString("  ›  "), color = WText, fontSize = 12.sp, maxLines = 1)
            }
            Box(Modifier.size(36.dp).clickable { refresh++ }, contentAlignment = Alignment.Center) {
                Text("⟳", color = WText, fontSize = 16.sp)
            }
        }
        // Quick access + command bar
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Chip("＋ New folder", WAccent) { newFolder = true }
            listOf("🏠 Home" to "", "⬇ Downloads" to "Download", "📄 Documents" to "Documents", "🖼 Pictures" to "Pictures", "📷 DCIM" to "DCIM")
                .forEach { (label, dir) ->
                    Chip(label, WText) {
                        val t = if (dir.isEmpty()) root else File(root, dir)
                        if (t.isDirectory) cur = t else Toast.makeText(ctx, "No $dir folder", Toast.LENGTH_SHORT).show()
                    }
                }
            Chip("🐍 Codehub", WText) { cur = File(ctx.filesDir, "codehub").apply { mkdirs() } }
        }
        if (!granted) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFFF4CE)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Allow file access to browse your storage.", color = WText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("Allow", color = WAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { grant() }.padding(6.dp))
            }
        }
        // File list
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(8.dp)
                .clip(RoundedCornerShape(8.dp)).background(Color.White)
        ) {
            if (files.isEmpty()) item { Text("This folder is empty", color = WSub, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
            items(files) { f ->
                Row(
                    Modifier.fillMaxWidth().combinedClickable(
                        onClick = {
                            when {
                                f.isDirectory -> cur = f
                                f.extension.lowercase() == "py" -> onOpenPy(f.path)
                                else -> Toast.makeText(ctx, "No preview for .${f.extension} yet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onLongClick = { target = f; mode = "menu" }
                    ).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(iconFor(f), fontSize = 22.sp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(f.name, color = WText, fontSize = 14.sp, maxLines = 1)
                        val meta = SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(Date(f.lastModified())) +
                            if (f.isFile) "  ·  ${humanSize(f.length())}" else ""
                        Text(meta, color = WSub, fontSize = 11.sp)
                    }
                }
            }
        }
        Text("${files.size} items", color = WSub, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }

    target?.let { t ->
        FileActions(t, mode, { mode = it }) { target = null; refresh++ }
    }

    if (newFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolder = false },
            title = { Text("New folder") },
            text = { TextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) File(cur, name.trim()).mkdirs()
                    newFolder = false; refresh++
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { newFolder = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FileActions(t: File, mode: String, setMode: (String) -> Unit, onDone: () -> Unit) {
    when (mode) {
        "rename" -> {
            var n by remember { mutableStateOf(t.name) }
            AlertDialog(
                onDismissRequest = onDone,
                title = { Text("Rename") },
                text = { TextField(value = n, onValueChange = { n = it }, singleLine = true) },
                confirmButton = {
                    TextButton(onClick = {
                        if (n.isNotBlank() && n != t.name) t.renameTo(File(t.parentFile, n.trim()))
                        onDone()
                    }) { Text("Rename") }
                },
                dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
            )
        }
        "delete" -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Delete ${t.name}?") },
            text = { Text(if (t.isDirectory) "This folder and everything in it will be deleted." else "This can't be undone.") },
            confirmButton = { TextButton(onClick = { t.deleteRecursively(); onDone() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
        )
        else -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text(t.name, maxLines = 1) },
            text = {
                Column {
                    TextButton(onClick = { setMode("rename") }) { Text("Rename") }
                    TextButton(onClick = { setMode("delete") }) { Text("Delete") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDone) { Text("Close") } }
        )
    }
}

@Composable
private fun Chip(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White)
            .border(1.dp, WLine, RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) { Text(label, color = color, fontSize = 12.sp) }
}
