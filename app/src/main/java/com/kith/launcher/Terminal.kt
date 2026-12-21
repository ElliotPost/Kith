package com.kith.launcher

import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// Kitsune tails. Edit freely, one string per row.
private val TAILS = listOf(
    """   (\   (\    ||    /)   /)""",
    """   ( \   ( \  ||   / )  / )""",
    """    ( \   ( \ ||  / )  / )""",
    """     \ \   \ \||/ /   / /""",
    """      \ \___\_\||/_/__/ /""",
    """       \_____\_||_/____/""",
    """              (__)"""
)

fun styled(s: String, c: Color) = AnnotatedString(s, SpanStyle(color = c))

fun logoLines(): List<AnnotatedString> =
    TAILS.mapIndexed { i, s ->
        styled(s, lerp(Color(0xFFFFE3C2), K.orange, i / (TAILS.size - 1f)))
    } + styled("        k i t s u n e", K.dim)

private fun infoLines(): List<AnnotatedString> = listOf(
    "OS" to "Kith 1.0 · Android ${Build.VERSION.RELEASE}",
    "Host" to "${Build.MANUFACTURER} ${Build.MODEL}",
    "Kernel" to (System.getProperty("os.version") ?: "linux"),
    "Shell" to "kith-sh"
).map { (k, v) ->
    buildAnnotatedString {
        withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k.padEnd(8)) }
        withStyle(SpanStyle(color = K.text)) { append(v) }
    }
}

private fun shortPath(cwd: File, home: File) =
    if (cwd.path.startsWith(home.path)) "~" + cwd.path.removePrefix(home.path) else cwd.path

private fun promptStr(cwd: File, home: File, cmd: String) = buildAnnotatedString {
    withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append("kith") }
    withStyle(SpanStyle(color = K.dim)) { append("@") }
    withStyle(SpanStyle(color = K.orange)) { append("android ") }
    withStyle(SpanStyle(color = K.magenta)) { append(shortPath(cwd, home) + " ") }
    withStyle(SpanStyle(color = K.green, fontWeight = FontWeight.Bold)) { append("❯ ") }
    withStyle(SpanStyle(color = K.text)) { append(cmd) }
}

private val HELP = listOf(
    "help       this list",
    "clear      clear the screen",
    "neofetch   system info",
    "cd <dir>   change directory",
    "exit       close terminal",
    "anything else runs in the Android shell (ls, pwd, cat, ping...)"
)

@Composable
fun TerminalApp(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val home = remember { ctx.filesDir }
    val scope = rememberCoroutineScope()
    val lines = remember {
        mutableStateListOf<AnnotatedString>().apply {
            addAll(logoLines()); add(AnnotatedString("")); add(styled("type help to begin", K.dim))
        }
    }
    var cwd by remember { mutableStateOf(home) }
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val history = remember { mutableStateListOf<String>() }
    var hIdx by remember { mutableIntStateOf(-1) }
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)

    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) list.animateScrollToItem(lines.size - 1) }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }

    fun submit() {
        val cmd = input.trim()
        input = ""
        hIdx = -1
        if (cmd.isNotEmpty()) history.add(cmd)
        lines.add(promptStr(cwd, home, cmd))
        if (cmd.isEmpty()) return
        scope.launch {
            when {
                cmd == "clear" -> lines.clear()
                cmd == "help" -> HELP.forEach { lines.add(styled(it, K.text)) }
                cmd == "neofetch" -> { lines.addAll(logoLines()); lines.addAll(infoLines()) }
                cmd == "exit" -> onClose()
                cmd == "cd" || cmd.startsWith("cd ") -> {
                    val arg = cmd.removePrefix("cd").trim()
                    val target = when {
                        arg.isEmpty() || arg == "~" -> home
                        arg.startsWith("/") -> File(arg)
                        else -> File(cwd, arg)
                    }.canonicalFile
                    if (target.isDirectory) cwd = target
                    else lines.add(styled("cd: $arg: no such directory", K.red))
                }
                else -> {
                    val out = withContext(Dispatchers.IO) {
                        try {
                            val p = ProcessBuilder("/system/bin/sh", "-c", cmd)
                                .directory(cwd).redirectErrorStream(true).start()
                            val watchdog = launch { delay(15_000); p.destroy() }
                            val txt = p.inputStream.bufferedReader().readText()
                            watchdog.cancel()
                            txt
                        } catch (e: Exception) {
                            "kith: ${e.message}"
                        }
                    }
                    out.trimEnd().lines().takeLast(400).forEach {
                        val bad = it.contains("not found") || it.contains("denied") || it.contains("No such file")
                        lines.add(styled(it, if (bad) K.red else K.text))
                    }
                }
            }
        }
    }

    MacWindow("kith@android: " + shortPath(cwd, home), Color(0xB3090C12), onClose) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = list) {
            items(lines.size) { i -> Text(lines[i], style = mono) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            listOf("↑", "↓", "|", "/", "~", "-", ".", "&&").forEach { k ->
                Text(
                    k, color = K.dim, style = mono.copy(fontSize = 14.sp),
                    modifier = Modifier.clickable {
                        when (k) {
                            "↑" -> if (history.isNotEmpty()) {
                                hIdx = if (hIdx == -1) history.lastIndex else maxOf(0, hIdx - 1)
                                input = history[hIdx]
                            }
                            "↓" -> if (hIdx != -1) {
                                if (hIdx < history.lastIndex) { hIdx++; input = history[hIdx] } else { hIdx = -1; input = "" }
                            }
                            else -> input += k
                        }
                        Unit
                    }.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(promptStr(cwd, home, ""), style = mono)
            BasicTextField(
                value = input, onValueChange = { input = it }, singleLine = true,
                textStyle = mono.copy(color = K.text),
                cursorBrush = SolidColor(K.green),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None, autoCorrect = false, imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
        }
    }
}
