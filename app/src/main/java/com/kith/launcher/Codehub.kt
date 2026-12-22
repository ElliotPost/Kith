package com.kith.launcher

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private const val STARTER_PY =
    "# Welcome to Codehub\n# Clean distraction-free editing right inside Kith.\n\ndef greet(name: str) -> str:\n    return f\"Hello, {name}!\"\n\nprint(greet(\"Kith\"))\n"

private data class LangSpec(
    val name: String,
    val badgeColor: Color,
    val keywords: Regex,
    val builtins: Regex,
    val comments: Regex,
    val strings: Regex,
    val numbers: Regex = Regex("""\b\d+(?:\.\d+)?\b"""),
    val defs: Regex = Regex("""\b(?:def|class|fun|function|interface|object)\s+([A-Za-z_]\w*)""")
)

private val LANG_PY = LangSpec(
    name = "Python",
    badgeColor = K.amber,
    keywords = Regex("""\b(?:and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|None|nonlocal|not|or|pass|raise|return|True|False|try|while|with|yield)\b"""),
    builtins = Regex("""\b(?:print|len|range|int|str|float|list|dict|set|tuple|open|input|enumerate|zip|map|filter|sum|min|max|abs|sorted|type|isinstance|self)\b"""),
    comments = Regex("""#[^\n]*"""),
    strings = Regex("""\x22{3}[\s\S]*?\x22{3}|'{3}[\s\S]*?'{3}|\x22(?:\\.|[^\x22\\\n])*\x22|'(?:\\.|[^'\\\n])*'""")
)

private val LANG_C_STYLE = LangSpec(
    name = "Code",
    badgeColor = K.arch,
    keywords = Regex("""\b(?:val|var|fun|class|object|interface|data|enum|sealed|override|private|public|internal|return|if|else|when|for|while|do|break|continue|import|package|const|let|function|async|await|export|default|try|catch|finally|null|true|false|this|super|new)\b"""),
    builtins = Regex("""\b(?:println|print|String|Int|Long|Float|Double|Boolean|List|Map|Set|console|log|remember|LaunchedEffect|Modifier|Color)\b"""),
    comments = Regex("""//[^\n]*|/\*[\s\S]*?\*/"""),
    strings = Regex("""\x22(?:\\.|[^\x22\\\n])*\x22|'(?:\\.|[^'\\\n])*'|`[\s\S]*?`""")
)

private val LANG_SH = LangSpec(
    name = "Shell",
    badgeColor = K.green,
    keywords = Regex("""\b(?:if|then|elif|else|fi|for|while|do|done|case|esac|in|function|return|exit|export|local|source)\b"""),
    builtins = Regex("""\b(?:echo|cd|ls|cp|mv|rm|mkdir|chmod|chown|grep|sed|awk|cat|curl|git|python3|sh|bash|find|head|tail)\b"""),
    comments = Regex("""#[^\n]*"""),
    strings = Regex("""\x22(?:\\.|[^\x22\\\n])*\x22|'[^']*'""")
)

private val LANG_DATA = LangSpec(
    name = "Data",
    badgeColor = K.magenta,
    keywords = Regex("""\b(?:true|false|null)\b"""),
    builtins = Regex(""""[^"]*"\s*:"""),
    comments = Regex("""^\s*#[^\n]*""", RegexOption.MULTILINE),
    strings = Regex("""\x22(?:\\.|[^\x22\\\n])*\x22""")
)

private fun langFor(file: File): LangSpec = when (file.extension.lowercase()) {
    "py" -> LANG_PY
    "kt", "kts", "java", "js", "ts", "tsx", "jsx", "css", "sql" -> LANG_C_STYLE.copy(name = file.extension.uppercase())
    "sh", "bash" -> LANG_SH
    "json", "yaml", "yml", "toml", "xml", "ini", "conf", "cfg" -> LANG_DATA.copy(name = file.extension.uppercase())
    else -> LANG_PY.copy(name = file.extension.uppercase().ifEmpty { "TXT" }, badgeColor = K.textSecondary)
}

private fun AnnotatedString.Builder.mark(src: String, re: Regex, color: Color, group: Int = 0) {
    for (m in re.findAll(src)) {
        val r = m.groups[group]?.range ?: continue
        if (r.first >= 0 && r.last + 1 <= src.length) {
            addStyle(SpanStyle(color = color), r.first, r.last + 1)
        }
    }
}

private fun highlightCode(src: String, spec: LangSpec): AnnotatedString = buildAnnotatedString {
    append(src)
    mark(src, spec.numbers, Color(0xFFF59E0B))
    mark(src, spec.builtins, Color(0xFF38BDF8))
    mark(src, spec.keywords, Color(0xFFC084FC))
    mark(src, spec.defs, Color(0xFF60A5FA), 1)
    mark(src, spec.strings, Color(0xFF86EFAC))
    mark(src, spec.comments, Color(0xFF64748B))
}

private class SyntaxHighlight(private val spec: LangSpec) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(highlightCode(text.text, spec), OffsetMapping.Identity)
}

private fun listWorkspaceFiles(dir: File): List<File> =
    (dir.listFiles()?.filter { it.isFile } ?: emptyList()).sortedBy { it.name.lowercase() }

@Composable
fun CodehubContent(
    isDesktop: Boolean,
    initialPath: String?,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val dir = remember {
        File(ctx.filesDir, "codehub").apply {
            mkdirs()
            if (listFiles().isNullOrEmpty()) File(this, "main.py").writeText(STARTER_PY)
        }
    }
    var files by remember { mutableStateOf(listWorkspaceFiles(dir)) }
    var current by remember(initialPath) {
        mutableStateOf(
            initialPath?.let { File(it) }?.takeIf { it.exists() } ?: files.first()
        )
    }
    var loaded by remember(current) { mutableStateOf<String?>(null) }
    var tf by remember(current) { mutableStateOf(TextFieldValue("")) }
    LaunchedEffect(current) {
        val txt = withContext(Dispatchers.IO) { runCatching { current.readText() }.getOrNull() }
        loaded = txt
        tf = TextFieldValue(txt ?: "")
    }
    val undoStack = remember(current) { mutableStateListOf<TextFieldValue>() }
    var showFiles by remember { mutableStateOf(isDesktop) }
    var newFile by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var fontSp by remember { mutableIntStateOf(13) }
    var wrapLines by remember { mutableStateOf(false) }
    var saveState by remember(current) { mutableStateOf("Saved") }

    val spec = remember(current) { langFor(current) }
    val transformation = remember(spec) { SyntaxHighlight(spec) }

    LaunchedEffect(current, tf.text, loaded) {
        if (loaded != null) {
            saveState = "Editing…"
            delay(480)
            val textToSave = tf.text
            val ok = withContext(Dispatchers.IO) { runCatching { current.writeText(textToSave) }.isSuccess }
            saveState = if (ok) "Saved" else "Error"
        }
    }

    fun flush() {
        if (loaded != null) runCatching { current.writeText(tf.text) }
    }

    fun switchTo(f: File) {
        flush()
        current = f
        if (!isDesktop) showFiles = false
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri != null) {
            runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(tf.text.toByteArray()) } }
                .onSuccess { Toast.makeText(ctx, "Exported ${current.name}", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Export failed", Toast.LENGTH_SHORT).show() }
        }
    }

    fun pushUndo(prev: TextFieldValue) {
        if (undoStack.isEmpty() || undoStack.last().text != prev.text) {
            undoStack.add(prev)
            if (undoStack.size > 40) undoStack.removeAt(0)
        }
    }

    fun insert(s: String) {
        pushUndo(tf)
        val a = tf.selection.min.coerceIn(0, tf.text.length)
        val b = tf.selection.max.coerceIn(0, tf.text.length)
        tf = TextFieldValue(tf.text.replaceRange(a, b, s), TextRange(a + s.length))
    }

    fun onEdit(n: TextFieldValue) {
        val o = tf
        if (n.text != o.text) pushUndo(o)
        if (n.text.length == o.text.length + 1 && n.selection.collapsed &&
            n.selection.start > 0 && n.text[n.selection.start - 1] == '\n'
        ) {
            val pos = n.selection.start
            val prevStart = n.text.lastIndexOf('\n', (pos - 2).coerceAtLeast(-1)) + 1
            val prev = n.text.substring(prevStart, pos - 1)
            var indent = prev.takeWhile { it == ' ' }
            if (prev.trimEnd().endsWith(":") || prev.trimEnd().endsWith("{")) indent += "    "
            tf = TextFieldValue(n.text.substring(0, pos) + indent + n.text.substring(pos), TextRange(pos + indent.length))
        } else {
            tf = n
        }
    }

    val codeStyle = TextStyle(
        color = Color(0xFFE2E8F0),
        fontFamily = FontFamily.Monospace,
        fontSize = fontSp.sp,
        lineHeight = (fontSp + 7).sp
    )
    val before = tf.text.substring(0, tf.selection.start.coerceIn(0, tf.text.length))
    val ln = before.count { it == '\n' } + 1
    val col = before.length - (before.lastIndexOf('\n') + 1) + 1
    val lineCount = tf.text.count { it == '\n' } + 1

    val imeVisible = rememberImeVisible()
    val sidebarVisible = isDesktop && showFiles && !imeVisible

    Row(modifier = modifier.fillMaxSize().background(K.editorBg)) {
        // Desktop persistent collapsible sidebar (auto-collapses when keyboard opens!)
        if (sidebarVisible) {
            Column(
                modifier = Modifier
                    .width(184.dp)
                    .fillMaxHeight()
                    .background(K.editorPanel)
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text("WORKSPACE", color = K.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, modifier = Modifier.weight(1f))
                    KGlyph(KIcon.PLUS, color = K.textSecondary, size = 14.dp, modifier = Modifier.clickable { newFile = true })
                }
                Spacer(Modifier.height(4.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    files.forEach { f ->
                        val active = f.path == current.path
                        val fSpec = langFor(f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable { switchTo(f) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(fSpec.badgeColor))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                f.name,
                                color = if (active) K.text else K.textSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(K.glassBorderSubtle))
        }

        Column(Modifier.weight(1f).fillMaxHeight()) {
            // Compact IDE Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(K.editorPanel)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorChip(if (showFiles) "Hide files" else "Files", icon = KIcon.FOLDER, active = showFiles) {
                    files = listWorkspaceFiles(dir)
                    showFiles = !showFiles
                }
                EditorChip("New", icon = KIcon.PLUS) { newFile = true }
                EditorChip("Undo", icon = KIcon.UNDO, enabled = undoStack.isNotEmpty()) {
                    if (undoStack.isNotEmpty()) tf = undoStack.removeAt(undoStack.lastIndex)
                }
                EditorChip("Wrap", icon = KIcon.WRAP, active = wrapLines) { wrapLines = !wrapLines }
                EditorChip("Export", icon = KIcon.DOWNLOAD) { flush(); saver.launch(current.name) }
                EditorChip("A−") { if (fontSp > 10) fontSp-- }
                EditorChip("A+") { if (fontSp < 22) fontSp++ }
                EditorChip("Delete", icon = KIcon.TRASH, danger = true) { confirmDelete = true }
                if (imeVisible) {
                    val kb = LocalSoftwareKeyboardController.current
                    val fm = LocalFocusManager.current
                    EditorChip("Done", active = true) {
                        kb?.hide()
                        fm.clearFocus()
                    }
                }
            }

            // Mobile slide-down file list
            AnimatedVisibility(
                visible = !isDesktop && showFiles,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .background(Color(0xFF10141C))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    files.forEach { f ->
                        val active = f.path == current.path
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color.White.copy(alpha = 0.09f) else Color.Transparent)
                                .clickable { switchTo(f) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(langFor(f).badgeColor))
                            Spacer(Modifier.width(10.dp))
                            Text(f.name, color = if (active) K.text else K.textSecondary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            // Active Tab Header (hidden while keyboard is open to maximize coding lines)
            if (!imeVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF10141C))
                        .border(width = 0.5.dp, color = K.glassBorderSubtle)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(spec.badgeColor))
                    Spacer(Modifier.width(8.dp))
                    Text(current.name, color = K.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Text(spec.name, color = spec.badgeColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Code Canvas
            val vs = rememberScrollState()
            val hs = rememberScrollState()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(vs)
                    .padding(top = 8.dp, bottom = 12.dp)
            ) {
                Text(
                    (1..lineCount).joinToString("\n"),
                    style = codeStyle.copy(color = Color(0xFF475569), textAlign = TextAlign.End),
                    modifier = Modifier.width(44.dp).padding(end = 10.dp)
                )
                Box(
                    modifier = if (wrapLines) {
                        Modifier.weight(1f).padding(end = 12.dp)
                    } else {
                        Modifier.weight(1f).horizontalScroll(hs).padding(end = 24.dp)
                    }
                ) {
                    BasicTextField(
                        value = tf,
                        onValueChange = { onEdit(it) },
                        textStyle = codeStyle,
                        cursorBrush = SolidColor(K.amber),
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false
                        ),
                        modifier = Modifier.widthIn(min = if (wrapLines) 100.dp else 320.dp).heightIn(min = 280.dp)
                    )
                }
            }

            // Ergonomic Coding Quick Keys
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(K.editorPanel)
                    .border(width = 0.5.dp, color = K.glassBorderSubtle)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("Tab", ":", "(", ")", "[", "]", "{", "}", "\"", "'", "=", "->", "#", "_", ".", ",").forEach { key ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .springClickable { insert(if (key == "Tab") "    " else key) }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, color = K.textSecondary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            // Status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0D14))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dotColor = when (saveState) {
                    "Saved" -> K.green
                    "Error" -> K.red
                    else -> K.amber
                }
                Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                Spacer(Modifier.width(6.dp))
                Text(saveState, color = K.dim, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("Ln $ln, Col $col  ·  UTF-8", color = K.dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = K.surfaceElevated,
            titleContentColor = K.text,
            textContentColor = K.textSecondary,
            title = { Text("Delete ${current.name}?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("This file will be permanently deleted from Codehub.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (current.parentFile?.path == dir.path) {
                        current.delete()
                        if (listWorkspaceFiles(dir).isEmpty()) File(dir, "main.py").writeText(STARTER_PY)
                        files = listWorkspaceFiles(dir)
                        current = files.first()
                    } else {
                        Toast.makeText(ctx, "Only Codehub workspace files can be deleted here", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Delete", color = K.red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = K.dim) } }
        )
    }

    if (newFile) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFile = false },
            containerColor = K.surfaceElevated,
            titleContentColor = K.text,
            title = { Text("New File", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("script.py", color = K.muted) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.06f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                        focusedTextColor = K.text,
                        unfocusedTextColor = K.text,
                        cursorColor = K.amber,
                        focusedIndicatorColor = K.amber
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = name.trim().replace(Regex("[^A-Za-z0-9_.-]"), "_")
                    if (clean.isNotEmpty()) {
                        val fileName = if (clean.contains(".")) clean else "$clean.py"
                        val f = File(dir, fileName)
                        if (!f.exists()) f.writeText("")
                        files = listWorkspaceFiles(dir)
                        switchTo(f)
                    }
                    newFile = false
                }) { Text("Create", color = K.amber) }
            },
            dismissButton = { TextButton(onClick = { newFile = false }) { Text("Cancel", color = K.dim) } }
        )
    }
}

@Composable
private fun EditorChip(
    label: String,
    icon: KIcon? = null,
    active: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bg = when {
        active -> K.arch.copy(alpha = 0.20f)
        danger -> K.red.copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = if (enabled) 0.06f else 0.02f)
    }
    val fg = when {
        !enabled -> K.muted
        active -> K.arch
        danger -> K.red
        else -> K.textSecondary
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .springClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            KGlyph(icon, color = fg, size = 13.dp)
            Spacer(Modifier.width(5.dp))
        }
        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
