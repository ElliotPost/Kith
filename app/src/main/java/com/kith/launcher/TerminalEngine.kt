package com.kith.launcher

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicInteger

private val SESSION_SEQ = AtomicInteger(1)
private const val MAX_LINES = 1500
private const val SENTINEL_PREFIX = "__KITH_STATE__"

/**
 * Real persistent interactive Android shell session backed by /system/bin/sh.
 * Maintains working directory, environment variables, shell functions, streaming I/O,
 * and honest Android tool availability detection.
 */
class TerminalSession(
    private val context: Context,
    val title: String = "sh #${SESSION_SEQ.getAndIncrement()}",
    private val homeDir: File = context.filesDir
) {
    val id: Int = SESSION_SEQ.get()
    val lines = mutableStateListOf<AnnotatedString>()
    var cwdPath by mutableStateOf(homeDir.absolutePath)
        private set
    var alive by mutableStateOf(false)
        private set
    var lastExit by mutableIntStateOf(0)
        private set
    var cols by mutableIntStateOf(64)
        private set
    var rows by mutableIntStateOf(24)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var process: Process? = null
    private var stdin: BufferedWriter? = null
    private var readerJob: Job? = null

    fun shortCwd(): String =
        if (cwdPath.startsWith(homeDir.absolutePath)) "~" + cwdPath.removePrefix(homeDir.absolutePath)
        else cwdPath

    fun start(welcomeLines: List<AnnotatedString> = emptyList()) {
        stop()
        if (welcomeLines.isNotEmpty() && lines.isEmpty()) {
            lines.addAll(welcomeLines)
        }
        scope.launch {
            runCatching {
                val pb = ProcessBuilder("/system/bin/sh")
                    .directory(File(cwdPath).takeIf { it.isDirectory } ?: homeDir)
                    .redirectErrorStream(true)
                val env = pb.environment()
                env["HOME"] = homeDir.absolutePath
                env["TERM"] = "xterm-256color"
                env["COLUMNS"] = cols.toString()
                env["LINES"] = rows.toString()
                env["PS1"] = ""

                val proc = pb.start()
                process = proc
                stdin = BufferedWriter(OutputStreamWriter(proc.outputStream))
                withContext(Dispatchers.Main) { alive = true }

                readerJob = scope.launch {
                    val reader = proc.inputStream.bufferedReader()
                    try {
                        while (true) {
                            val raw = reader.readLine() ?: break
                            if (raw.startsWith(SENTINEL_PREFIX)) {
                                val parts = raw.removePrefix(SENTINEL_PREFIX).split("|", limit = 2)
                                val exitCode = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                val newDir = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
                                withContext(Dispatchers.Main) {
                                    lastExit = exitCode
                                    if (newDir != null) cwdPath = newDir
                                }
                            } else {
                                withContext(Dispatchers.Main) {
                                    appendLine(raw)
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Stream closed on interrupt/exit
                    } finally {
                        val code = runCatching { proc.waitFor() }.getOrDefault(-1)
                        withContext(Dispatchers.Main) {
                            alive = false
                            lastExit = code
                        }
                    }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    alive = false
                    lastExit = 1
                    appendStyled("kith-sh: failed to start shell: ${err.message}", K.red)
                }
            }
        }
    }

    fun resize(newCols: Int, newRows: Int) {
        val c = newCols.coerceIn(24, 240)
        val r = newRows.coerceIn(8, 120)
        if (c == cols && r == rows) return
        cols = c
        rows = r
        // Export updated terminal dimensions silently to the live shell
        scope.launch {
            runCatching {
                stdin?.let {
                    it.write("export COLUMNS=$c LINES=$r\n")
                    it.flush()
                }
            }
        }
    }

    fun sendCommand(rawCmd: String) {
        val cmd = rawCmd.trimEnd()
        if (cmd.isBlank()) {
            appendPrompt("")
            return
        }
        appendPrompt(cmd)
        if (!alive) {
            appendStyled("[session ended — tap Restart to start a new shell]", K.amber)
            return
        }
        scope.launch {
            runCatching {
                stdin?.let { w ->
                    w.write(cmd)
                    w.write("\n")
                    // Emit sentinel to sync exit code & live pwd back into Kith chrome
                    w.write("printf '${SENTINEL_PREFIX}%d|%s\\n' \"$?\" \"\$PWD\"\n")
                    w.flush()
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    appendStyled("kith-sh: write error: ${err.message}", K.red)
                }
            }
        }
    }

    fun sendRawInput(text: String) {
        if (!alive) return
        scope.launch {
            runCatching {
                stdin?.let { w ->
                    w.write(text)
                    w.flush()
                }
            }
        }
    }

    fun sendEof() {
        scope.launch {
            runCatching { stdin?.close() }
        }
    }

    fun interruptAndRestart() {
        appendStyled("^C (session interrupted — restarting shell)", K.amber)
        stop()
        start()
    }

    fun clear() {
        lines.clear()
    }

    fun appendStyled(text: String, color: Color, bold: Boolean = false) {
        appendAnnotated(
            AnnotatedString(text, SpanStyle(color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
        )
    }

    fun appendAnnotated(line: AnnotatedString) {
        lines.add(line)
        if (lines.size > MAX_LINES) {
            lines.removeRange(0, lines.size - MAX_LINES)
        }
    }

    fun appendPrompt(cmd: String) {
        appendAnnotated(
            buildAnnotatedString {
                withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append("kith") }
                withStyle(SpanStyle(color = K.muted)) { append("@") }
                withStyle(SpanStyle(color = K.amber)) { append("android ") }
                withStyle(SpanStyle(color = K.magenta)) { append(shortCwd() + " ") }
                withStyle(SpanStyle(color = K.green, fontWeight = FontWeight.Bold)) { append("❯ ") }
                withStyle(SpanStyle(color = K.text)) { append(cmd) }
            }
        )
    }

    private fun appendLine(text: String) {
        val color = when {
            text.contains("not found", ignoreCase = true) ||
                text.contains("Permission denied", ignoreCase = true) ||
                text.contains("No such file", ignoreCase = true) ||
                text.contains("cannot ", ignoreCase = true) -> K.red
            else -> K.text
        }
        appendStyled(text, color)
    }

    fun dumpPlainText(): String = lines.joinToString("\n") { it.text }

    fun stop() {
        readerJob?.cancel()
        readerJob = null
        runCatching { stdin?.close() }
        stdin = null
        runCatching { process?.destroy() }
        process = null
        alive = false
    }

    fun dispose() {
        stop()
        scope.cancel()
    }
}

/**
 * Probes which CLI utilities genuinely exist in Android's environment so Kith never fakes Linux support.
 */
fun probeAndroidShellCapabilities(): List<Pair<String, Boolean>> {
    val checks = listOf(
        "sh" to listOf("/system/bin/sh"),
        "toybox" to listOf("/system/bin/toybox"),
        "ping" to listOf("/system/bin/ping"),
        "python3" to listOf("/data/data/com.termux/files/usr/bin/python3", "/usr/bin/python3"),
        "git" to listOf("/data/data/com.termux/files/usr/bin/git", "/usr/bin/git"),
        "curl" to listOf("/system/bin/curl", "/data/data/com.termux/files/usr/bin/curl"),
        "ssh" to listOf("/data/data/com.termux/files/usr/bin/ssh", "/usr/bin/ssh")
    )
    return checks.map { (name, paths) ->
        name to paths.any { File(it).canExecute() }
    }
}

fun shellCapabilitySummary(): String {
    val caps = probeAndroidShellCapabilities()
    val avail = caps.filter { it.second }.joinToString(", ") { it.first }
    return "Android /system/bin/sh (API ${Build.VERSION.SDK_INT}) · Found: ${avail.ifEmpty { "sh" }} · Note: full GNU/Linux packages (apt/pkg/sudo) require Termux."
}
