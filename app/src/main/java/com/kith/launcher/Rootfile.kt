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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FileSort(val label: String) { NAME("Name"), DATE("Date"), SIZE("Size") }

private data class QuickPlace(val label: String, val icon: KIcon, val subPath: String?, val isCodehub: Boolean = false)

private val QUICK_PLACES = listOf(
    QuickPlace("Storage", KIcon.HOME, ""),
    QuickPlace("Downloads", KIcon.DOWNLOADS, "Download"),
    QuickPlace("Documents", KIcon.DOCS, "Documents"),
    QuickPlace("Pictures", KIcon.IMAGE, "Pictures"),
    QuickPlace("DCIM", KIcon.CAMERA, "DCIM"),
    QuickPlace("Codehub", KIcon.CODE, null, isCodehub = true)
)

fun hasFileAccess(c: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(c, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

private fun fileVisual(f: File): Pair<KIcon, Color> {
    if (f.isDirectory) return KIcon.FOLDER to Color(0xFF4FB3FF)
    return when (f.extension.lowercase()) {
        "py" -> KIcon.CODE to K.amber
        "kt", "kts", "java", "js", "ts", "tsx", "jsx", "sh", "bash", "html", "css", "sql" -> KIcon.CODE to K.arch
        "json", "xml", "yaml", "yml", "toml", "ini", "conf", "cfg" -> KIcon.FILE to K.magenta
        "md", "txt", "csv", "log" -> KIcon.DOCS to K.textSecondary
        "png", "jpg", "jpeg", "gif", "webp", "svg" -> KIcon.IMAGE to K.teal
        "mp4", "mkv", "mov", "webm" -> KIcon.VIDEO to K.red
        "mp3", "wav", "flac", "ogg", "m4a" -> KIcon.AUDIO to K.green
        "zip", "rar", "7z", "tar", "gz", "apk" -> KIcon.ARCHIVE to K.yellow
        else -> KIcon.FILE to K.dim
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RootfileContent(
    isDesktop: Boolean,
    initialSubPath: String? = null,
    onOpenCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tick = rememberResumeTick()
    var refresh by remember { mutableIntStateOf(0) }
    val root = remember { Environment.getExternalStorageDirectory() }
    val codehubDir = remember { File(ctx.filesDir, "codehub").apply { mkdirs() } }
    var cur by remember(initialSubPath) {
        mutableStateOf(
            when (initialSubPath) {
                "__codehub__" -> codehubDir
                null, "" -> root
                else -> File(root, initialSubPath).takeIf { it.isDirectory } ?: root
            }
        )
    }
    val granted = remember(tick, refresh) { hasFileAccess(ctx) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(FileSort.NAME) }
    var gridView by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<File?>(null) }
    var actionMode by remember { mutableStateOf("menu") }
    val storage = remember(refresh) { readStorage() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
    }

    val allFiles by produceState<List<File>>(initialValue = emptyList(), cur, refresh, granted, query, sort) {
        value = withContext(Dispatchers.IO) {
            val raw = (cur.listFiles()?.toList() ?: emptyList())
                .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            val comparator: Comparator<File> = when (sort) {
                FileSort.NAME -> compareBy({ !it.isDirectory }, { it.name.lowercase() })
                FileSort.DATE -> compareBy({ !it.isDirectory }, { -it.lastModified() })
                FileSort.SIZE -> compareBy({ !it.isDirectory }, { if (it.isDirectory) 0L else -it.length() }, { it.name.lowercase() })
            }
            raw.sortedWith(comparator)
        }
    }

    val canUp = cur.path != root.path && cur.path != codehubDir.path && cur.parentFile != null
    fun navigate(place: QuickPlace) {
        query = ""
        val target = when {
            place.isCodehub -> codehubDir.apply { mkdirs() }
            place.subPath.isNullOrEmpty() -> root
            else -> File(root, place.subPath)
        }
        if (target.isDirectory) cur = target
        else Toast.makeText(ctx, "${place.label} folder not found", Toast.LENGTH_SHORT).show()
    }

    fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            } catch (_: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            permLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }

    fun openFile(f: File) {
        when {
            f.isDirectory -> { query = ""; cur = f }
            isEditableFile(f) -> onOpenCode(f.path)
            else -> Toast.makeText(ctx, "No built-in preview for .${f.extension.ifEmpty { "file" }}", Toast.LENGTH_SHORT).show()
        }
    }

    val isCodehubCur = cur.path.startsWith(codehubDir.path)
    val basePath = if (isCodehubCur) codehubDir.path else root.path
    val crumbs = cur.path.removePrefix(basePath).split("/").filter { it.isNotEmpty() }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(0xFF0E131D))) {
        val showSidebar = isDesktop && maxHeight.value >= 460f
        Row(modifier = Modifier.fillMaxSize()) {
        // Desktop Sidebar (shown on taller screens/tablets; compact landscape uses horizontal filter chips so files get full space!)
        if (showSidebar) {
            Column(
                modifier = Modifier
                    .width(176.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF0B0F17))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    "FAVORITES",
                    color = K.muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                QUICK_PLACES.forEach { place ->
                    val targetPath = when {
                        place.isCodehub -> codehubDir.path
                        place.subPath.isNullOrEmpty() -> root.path
                        else -> File(root, place.subPath).path
                    }
                    val selected = cur.path == targetPath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.11f) else Color.Transparent)
                            .clickable { navigate(place) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KGlyph(place.icon, color = if (selected) K.arch else K.dim, size = 15.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(
                            place.label,
                            color = if (selected) K.text else K.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                // Storage mini meter
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text("STORAGE", color = K.muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.10f))) {
                        Box(
                            Modifier
                                .fillMaxWidth(storage.fraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (storage.fraction > 0.85f) K.red else K.arch)
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "${formatBytes(storage.usedBytes)} / ${formatBytes(storage.totalBytes)}",
                        color = K.dim,
                        fontSize = 10.sp
                    )
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(K.glassBorderSubtle))
        }

        // Main Pane
        Column(Modifier.weight(1f).fillMaxHeight()) {
            // Toolbar (path + search + view toggles)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111722))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallIconBtn(KIcon.BACK, enabled = canUp) { if (canUp) cur.parentFile?.let { query = ""; cur = it } }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isCodehubCur) "Codehub" else "Storage",
                        color = if (crumbs.isEmpty()) K.text else K.dim,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { query = ""; cur = if (isCodehubCur) codehubDir else root }
                    )
                    crumbs.forEachIndexed { idx, part ->
                        Text("  /  ", color = K.muted, fontSize = 11.sp)
                        Text(
                            part,
                            color = if (idx == crumbs.lastIndex) K.text else K.dim,
                            fontSize = 12.sp,
                            fontWeight = if (idx == crumbs.lastIndex) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
                SmallIconBtn(if (gridView) KIcon.LIST else KIcon.GRID) { gridView = !gridView }
                SmallIconBtn(KIcon.SORT) {
                    val vals = FileSort.entries
                    sort = vals[(vals.indexOf(sort) + 1) % vals.size]
                    Toast.makeText(ctx, "Sorted by ${sort.label}", Toast.LENGTH_SHORT).show()
                }
                SmallIconBtn(KIcon.PLUS) { newFolder = true }
                SmallIconBtn(KIcon.REFRESH) { refresh++ }
            }

            // Search bar inside current folder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KGlyph(KIcon.SEARCH, color = K.dim, size = 14.dp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Filter in ${cur.name.ifEmpty { "Storage" }}…", color = K.muted, fontSize = 12.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = K.text, fontSize = 12.sp),
                        cursorBrush = SolidColor(K.arch),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    KGlyph(KIcon.CLOSE, color = K.dim, size = 14.dp, modifier = Modifier.clickable { query = "" })
                }
            }

            // Quick Places chip strip (portrait & compact landscape)
            if (!showSidebar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_PLACES.forEach { place ->
                        val targetPath = when {
                            place.isCodehub -> codehubDir.path
                            place.subPath.isNullOrEmpty() -> root.path
                            else -> File(root, place.subPath).path
                        }
                        val selected = cur.path == targetPath
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) K.arch.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                                .border(
                                    1.dp,
                                    if (selected) K.arch.copy(alpha = 0.48f) else K.glassBorderSubtle,
                                    RoundedCornerShape(20.dp)
                                )
                                .springClickable { navigate(place) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KGlyph(place.icon, color = if (selected) K.arch else K.dim, size = 13.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(place.label, color = if (selected) K.text else K.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Permission callout banner
            AnimatedVisibility(visible = !granted && !isCodehubCur, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(K.amber.copy(alpha = 0.13f))
                        .border(1.dp, K.amber.copy(alpha = 0.36f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KGlyph(KIcon.INFO, color = K.amber, size = 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Storage permission is required to browse device files.",
                        color = K.text,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(K.amber)
                            .springClickable { requestAccess() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Allow", color = K.bg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // File list / grid with smooth animated transition
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (allFiles.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        KGlyph(KIcon.FOLDER, color = K.muted, size = 40.dp, strokeRatio = 0.06f)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (query.isNotBlank()) "No matches for \"$query\"" else "This folder is empty",
                            color = K.dim,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = gridView,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "file_view_mode"
                    ) { isGrid ->
                        if (isGrid) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 96.dp),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(allFiles, key = { it.path }) { f ->
                                    val (icon, tint) = fileVisual(f)
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.04f))
                                            .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(12.dp))
                                            .combinedClickable(
                                                onClick = { openFile(f) },
                                                onLongClick = { actionTarget = f; actionMode = "menu" }
                                            )
                                            .padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            KGlyph(icon, color = tint, size = 22.dp)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            f.name,
                                            color = K.text,
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(allFiles, key = { it.path }) { f ->
                                    val (icon, tint) = fileVisual(f)
                                    val dateStr = remember(f.lastModified()) {
                                        SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault()).format(Date(f.lastModified()))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .combinedClickable(
                                                onClick = { openFile(f) },
                                                onLongClick = { actionTarget = f; actionMode = "menu" }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            KGlyph(icon, color = tint, size = 18.dp)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(f.name, color = K.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                if (f.isFile) "$dateStr  ·  ${formatBytes(f.length())}" else dateStr,
                                                color = K.dim,
                                                fontSize = 11.sp
                                            )
                                        }
                                        if (f.isDirectory) {
                                            KGlyph(KIcon.CHEVRON_RIGHT, color = K.muted, size = 14.dp)
                                        } else if (isEditableFile(f)) {
                                            Text("Edit", color = K.arch, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Footer status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0F17))
                    .border(width = 0.5.dp, color = K.glassBorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${allFiles.size} item${if (allFiles.size == 1) "" else "s"}", color = K.dim, fontSize = 11.sp)
                Spacer(Modifier.width(12.dp))
                Text("Sort: ${sort.label}", color = K.muted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("Long-press for actions", color = K.muted, fontSize = 10.sp)
            }
        }
        }
    }

    actionTarget?.let { t ->
        DarkFileActionDialog(
            target = t,
            mode = actionMode,
            setMode = { actionMode = it },
            onEdit = {
                actionTarget = null
                onOpenCode(t.path)
            },
            onCopyPath = {
                clipboard.setText(AnnotatedString(t.path))
                Toast.makeText(ctx, "Path copied", Toast.LENGTH_SHORT).show()
                actionTarget = null
            },
            onDone = {
                actionTarget = null
                refresh++
            }
        )
    }

    if (newFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolder = false },
            containerColor = K.surfaceElevated,
            titleContentColor = K.text,
            textContentColor = K.textSecondary,
            title = { Text("New Folder", fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("Folder name", color = K.muted) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.06f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                        focusedTextColor = K.text,
                        unfocusedTextColor = K.text,
                        cursorColor = K.arch,
                        focusedIndicatorColor = K.arch
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        val created = File(cur, trimmed).mkdirs()
                        if (!created) Toast.makeText(ctx, "Could not create folder", Toast.LENGTH_SHORT).show()
                    }
                    newFolder = false
                    refresh++
                }) { Text("Create", color = K.arch) }
            },
            dismissButton = { TextButton(onClick = { newFolder = false }) { Text("Cancel", color = K.dim) } }
        )
    }
}

@Composable
private fun SmallIconBtn(icon: KIcon, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.06f else 0.02f))
            .springClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        KGlyph(icon, color = if (enabled) K.textSecondary else K.muted, size = 15.dp)
    }
}

@Composable
private fun DarkFileActionDialog(
    target: File,
    mode: String,
    setMode: (String) -> Unit,
    onEdit: () -> Unit,
    onCopyPath: () -> Unit,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    when (mode) {
        "rename" -> {
            var n by remember { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = onDone,
                containerColor = K.surfaceElevated,
                titleContentColor = K.text,
                title = { Text("Rename", fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
                text = {
                    TextField(
                        value = n,
                        onValueChange = { n = it },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.06f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                            focusedTextColor = K.text,
                            unfocusedTextColor = K.text,
                            cursorColor = K.arch,
                            focusedIndicatorColor = K.arch
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val clean = n.trim()
                        if (clean.isNotEmpty() && clean != target.name) {
                            val ok = target.renameTo(File(target.parentFile, clean))
                            if (!ok) Toast.makeText(ctx, "Rename failed", Toast.LENGTH_SHORT).show()
                        }
                        onDone()
                    }) { Text("Rename", color = K.arch) }
                },
                dismissButton = { TextButton(onClick = onDone) { Text("Cancel", color = K.dim) } }
            )
        }
        "delete" -> AlertDialog(
            onDismissRequest = onDone,
            containerColor = K.surfaceElevated,
            titleContentColor = K.text,
            textContentColor = K.textSecondary,
            title = { Text("Delete \"${target.name}\"?", fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                Text(if (target.isDirectory) "This folder and all of its contents will be permanently removed." else "This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    target.deleteRecursively()
                    onDone()
                }) { Text("Delete", color = K.red) }
            },
            dismissButton = { TextButton(onClick = onDone) { Text("Cancel", color = K.dim) } }
        )
        else -> AlertDialog(
            onDismissRequest = onDone,
            containerColor = K.surfaceElevated,
            titleContentColor = K.text,
            title = { Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isEditableFile(target)) {
                        DialogRow(KIcon.CODE, "Open in Codehub", K.arch, onEdit)
                    }
                    DialogRow(KIcon.COPY, "Copy full path", K.textSecondary, onCopyPath)
                    DialogRow(KIcon.EDIT, "Rename", K.textSecondary) { setMode("rename") }
                    DialogRow(KIcon.TRASH, "Delete", K.red) { setMode("delete") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDone) { Text("Close", color = K.dim) } }
        )
    }
}

@Composable
private fun DialogRow(icon: KIcon, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KGlyph(icon, color = color, size = 16.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
