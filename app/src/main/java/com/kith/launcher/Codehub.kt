package com.kith.launcher

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

private val CBg = Color(0xFF1E1E1E)
private val CPanel = Color(0xFF252526)
private val CText = Color(0xFFD4D4D4)
private val CBlue = Color(0xFF007ACC)

private const val STARTER = "# Welcome to Codehub\nname = input(\"Your name: \")\nprint(f\"Hello, {name}!\")\n"

// ---------- Python syntax highlighting ----------
private val KW = Regex("""\b(?:and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|None|nonlocal|not|or|pass|raise|return|True|False|try|while|with|yield)\b""")
private val BUILTIN = Regex("""\b(?:print|len|range|int|str|float|list|dict|set|tuple|open|input|enumerate|zip|map|filter|sum|min|max|abs|sorted|type|isinstance|self)\b""")
private val NUM = Regex("""\b\d+(?:\.\d+)?\b""")
private val DEF = Regex("""\b(?:def|class)\s+([A-Za-z_]\w*)""")
private val STR = Regex("""\x22{3}[\s\S]*?\x22{3}|'{3}[\s\S]*?'{3}|\x22(?:\\.|[^\x22\\\n])*\x22|'(?:\\.|[^'\\\n])*'""")
private val COM = Regex("""#[^\n]*""")

private fun AnnotatedString.Builder.mark(src: String, re: Regex, c: Color, g: Int = 0) {
    for (m in re.findAll(src)) {
        val r = m.groups[g]?.range ?: continue
        addStyle(SpanStyle(color = c), r.first, r.last + 1)
    }
}

private fun highlight(src: String): AnnotatedString = buildAnnotatedString {
    append(src)
    mark(src, NUM, Color(0xFFB5CEA8))
    mark(src, BUILTIN, Color(0xFF4FC1FF))
    mark(src, KW, Color(0xFFC586C0))
    mark(src, DEF, Color(0xFFDCDCAA), 1)
    mark(src, STR, Color(0xFFCE9178))
    mark(src, COM, Color(0xFF6A9955))
}

private object PyHighlight : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(highlight(text.text), OffsetMapping.Identity)
}

private fun listPy(dir: File): List<File> =
    (dir.listFiles()?.filter { it.isFile } ?: emptyList()).sortedBy { it.name.lowercase() }

@Composable
fun CodehubApp(initialPath: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val dir = remember {
        File(ctx.filesDir, "codehub").apply {
            mkdirs()
            if (listFiles().isNullOrEmpty()) File(this, "main.py").writeText(STARTER)
        }
    }
    var files by remember { mutableStateOf(listPy(dir)) }
    var current by remember { mutableStateOf(initialPath?.let { File(it) } ?: files.first()) }
    val loaded = remember(current) { runCatching { current.readText() }.getOrNull() }
    var tf by remember(current) { mutableStateOf(TextFieldValue(loaded ?: "")) }
    var showFiles by remember { mutableStateOf(false) }
    var newFile by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var fontSp by remember { mutableIntStateOf(13) }

    // Autosave (only when the file was read successfully)
    LaunchedEffect(current, tf.text) {
        if (loaded != null) { delay(600); runCatching { current.writeText(tf.text) } }
    }
    fun flush() { if (loaded != null) runCatching { current.writeText(tf.text) } }
    fun switchTo(f: File) { flush(); current = f; showFiles = false }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-python")) { uri: Uri? ->
        if (uri != null) {
            runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(tf.text.toByteArray()) } }
                .onSuccess { Toast.makeText(ctx, "Downloaded", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Download failed", Toast.LENGTH_SHORT).show() }
        }
    }

    fun insert(s: String) {
        val a = tf.selection.min
        val b = tf.selection.max
        tf = TextFieldValue(tf.text.replaceRange(a, b, s), TextRange(a + s.length))
    }
    fun onEdit(n: TextFieldValue) {
        val o = tf
        if (n.text.length == o.text.length + 1 && n.selection.collapsed &&
            n.selection.start > 0 && n.text[n.selection.start - 1] == '\n'
        ) {
            val pos = n.selection.start
            val prevStart = n.text.lastIndexOf('\n', pos - 2) + 1
            val prev = n.text.substring(prevStart, pos - 1)
            var indent = prev.takeWhile { it == ' ' }
            if (prev.trimEnd().endsWith(":")) indent += "    "
            tf = TextFieldValue(n.text.substring(0, pos) + indent + n.text.substring(pos), TextRange(pos + indent.length))
        } else tf = n
    }

    val style = TextStyle(color = CText, fontFamily = FontFamily.Monospace, fontSize = fontSp.sp, lineHeight = (fontSp + 7).sp)
    val before = tf.text.substring(0, tf.selection.start.coerceIn(0, tf.text.length))
    val ln = before.count { it == '\n' } + 1
    val col = before.length - (before.lastIndexOf('\n') + 1) + 1
    val lineCount = tf.text.count { it == '\n' } + 1

    MacWindow("Codehub — ${current.name}", CBg, onClose = { flush(); onClose() }) {
        // Toolbar
        Row(
            Modifier.fillMaxWidth().background(CPanel).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Tool("☰ Files") { files = listPy(dir); showFiles = !showFiles }
            Tool("＋ New") { newFile = true }
            Tool("⬇ Download") { flush(); saver.launch(current.name) }
            Tool("A−") { if (fontSp > 9) fontSp-- }
            Tool("A+") { if (fontSp < 22) fontSp++ }
            Tool("🗑 Delete") { confirmDelete = true }
        }
        if (showFiles) {
            Column(Modifier.fillMaxWidth().heightIn(max = 160.dp).background(CPanel).verticalScroll(rememberScrollState())) {
                files.forEach { f ->
                    Text(
                        "🐍 ${f.name}", color = if (f == current) Color.White else CText, fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth().clickable { switchTo(f) }.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        // Tab
        Row(Modifier.fillMaxWidth().background(CPanel)) {
            Box(Modifier.background(CBg).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text("🐍 ${current.name}", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
        // Editor
        val vs = rememberScrollState()
        val hs = rememberScrollState()
        Row(Modifier.weight(1f).fillMaxWidth().verticalScroll(vs)) {
            Text(
                (1..lineCount).joinToString("\n"),
                style = style.copy(color = Color(0xFF6E7681), textAlign = TextAlign.End),
                modifier = Modifier.width(42.dp).padding(end = 8.dp, top = 8.dp)
            )
            Box(Modifier.weight(1f).horizontalScroll(hs).padding(top = 8.dp)) {
                BasicTextField(
                    value = tf, onValueChange = { onEdit(it) },
                    textStyle = style, cursorBrush = SolidColor(Color.White),
                    visualTransformation = PyHighlight, softWrap = false,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false),
                    modifier = Modifier.widthIn(min = 300.dp).heightIn(min = 300.dp)
                )
            }
        }
        // Quick keys
        Row(
            Modifier.fillMaxWidth().background(CPanel).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            listOf("Tab", ":", "(", ")", "[", "]", "{", "}", "\"", "'", "=", "#", "_", ".", ",").forEach { k ->
                Text(
                    k, color = CText, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable { insert(if (k == "Tab") "    " else k) }.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        // Status bar
        Row(Modifier.fillMaxWidth().background(CBlue).padding(horizontal = 10.dp, vertical = 3.dp)) {
            Text("Python", color = Color.White, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text("Ln $ln, Col $col   UTF-8   Autosave", color = Color.White, fontSize = 11.sp)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${current.name}?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (current.parentFile?.path == dir.path) {
                        current.delete()
                        if (listPy(dir).isEmpty()) File(dir, "main.py").writeText(STARTER)
                        files = listPy(dir)
                        current = files.first()
                    } else Toast.makeText(ctx, "Only Codehub files can be deleted here", Toast.LENGTH_SHORT).show()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }

    if (newFile) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFile = false },
            title = { Text("New Python file") },
            text = { TextField(value = name, onValueChange = { name = it }, singleLine = true, placeholder = { Text("script") }) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = name.trim().replace(Regex("[^A-Za-z0-9_.-]"), "_")
                    if (clean.isNotEmpty()) {
                        val f = File(dir, if (clean.endsWith(".py")) clean else "$clean.py")
                        if (!f.exists()) f.writeText("")
                        files = listPy(dir)
                        switchTo(f)
                    }
                    newFile = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { newFile = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Tool(label: String, onClick: () -> Unit) {
    Text(
        label, color = CText, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF333337))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp)
    )
}
