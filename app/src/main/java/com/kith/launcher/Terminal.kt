package com.kith.launcher

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import kotlinx.coroutines.delay
import java.io.File

private val KITSUNE_ART = listOf(
    """         /\        /\         """,
    """        /  \______/  \        """,
    """       /  ░▒▓████▓▒░  \       """,
    """      / ░▒██  ░░  ██▒░ \      """,
    """     ( ░▒█ o ░  ░ o █▒░ )     """,
    """     (  ░▒▓▓  \/  ▓▓▒░  )     """,
    """      \  `░░\____/░░'  /      """,
    """    .-'\  `▒▓████▓▒'  /'-.    """,
    """   / ░▒ \   `░▒▒░'   / ▒░ \   """,
    """  ( ░▒▓█ \  /    \  / █▓▒░ )  """,
    """   \ ░▒▓█ \/ ░▒▒░ \/ █▓▒░ /   """,
    """    `-.░▒▓██████████▓▒░.-'    """,
    """       `-.░▒▓████▓▒░.-'       """,
    """          `-.░░░░.-'          """
)

private val KITH_WORDMARK = listOf(
    """██╗  ██╗██╗████████╗██╗  ██╗""",
    """██║ ██╔╝██║╚══██╔══╝██║  ██║""",
    """█████╔╝ ██║   ██║   ███████║""",
    """██╔═██╗ ██║   ██║   ██╔══██║""",
    """██║  ██╗██║   ██║   ██║  ██║""",
    """╚═╝  ╚═╝╚═╝   ╚═╝   ╚═╝  ╚═╝"""
)

private val BUILTIN_COMMANDS = listOf(
    "help", "neofetch", "fastfetch", "sysinfo", "clear", "art", "banner", "exit",
    "ls", "cd", "pwd", "cat", "echo", "mkdir", "rm", "cp", "mv", "touch", "grep", "find", "chmod", "head", "tail", "uname"
)

private fun styledLine(s: String, c: Color, bold: Boolean = false) =
    AnnotatedString(s, SpanStyle(color = c, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))

private fun artColor(rowIndex: Int, total: Int): Color {
    val t = if (total <= 1) 0f else rowIndex.toFloat() / (total - 1f)
    return if (t < 0.45f) lerp(Color(0xFFFFE7C8), K.amber, t / 0.45f)
    else lerp(K.amber, K.amberDeep, (t - 0.45f) / 0.55f)
}

private fun kitsuneLines(): List<AnnotatedString> =
    KITSUNE_ART.mapIndexed { i, line -> styledLine(line, artColor(i, KITSUNE_ART.size)) }

private fun wordmarkLines(): List<AnnotatedString> =
    KITH_WORDMARK.mapIndexed { i, line ->
        styledLine(line, lerp(Color.White, K.arch, i / (KITH_WORDMARK.size - 1f)))
    }

private fun buildSysSpecs(ctx: Context, session: TerminalSession): List<Pair<String, String>> {
    val mem = readMemory(ctx)
    val sto = readStorage()
    val bat = readBattery(ctx)
    val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"
    return listOf(
        "OS" to "Kith 2.0 · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Host" to deviceSummary(),
        "Arch" to "$arch · ${session.cols}x${session.rows}",
        "Shell" to "/system/bin/sh (persistent)",
        "Uptime" to formatUptime(),
        "Memory" to "${formatBytes(mem.usedBytes)} / ${formatBytes(mem.totalBytes)}",
        "Disk" to "${formatBytes(sto.usedBytes)} / ${formatBytes(sto.totalBytes)}",
        "Battery" to "${bat.pct}%${if (bat.charging) " ⚡" else ""}"
    )
}

private fun compactWelcomeLines(ctx: Context, session: TerminalSession): List<AnnotatedString> {
    val specs = buildSysSpecs(ctx, session)
    return buildList {
        add(buildAnnotatedString {
            withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append("kith") }
            withStyle(SpanStyle(color = K.muted)) { append("@") }
            withStyle(SpanStyle(color = K.amber, fontWeight = FontWeight.Bold)) { append("android") }
            withStyle(SpanStyle(color = K.dim)) { append("  ·  /system/bin/sh") }
        })
        add(styledLine("──────────────────────────────────────────", K.muted))
        // Clean 2-column compact rows so it fits comfortably on landscape phones without clipping!
        val pairs = specs.chunked(2)
        pairs.forEach { chunk ->
            add(buildAnnotatedString {
                val (k1, v1) = chunk[0]
                withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k1.padEnd(8)) }
                withStyle(SpanStyle(color = K.text)) { append(v1.take(24).padEnd(26)) }
                if (chunk.size > 1) {
                    val (k2, v2) = chunk[1]
                    withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k2.padEnd(8)) }
                    withStyle(SpanStyle(color = K.text)) { append(v2.take(26)) }
                }
            })
        }
        add(styledLine("Type `help` for commands · `neofetch` for ASCII art.", K.dim))
    }
}

private fun paletteSwatchLine(): AnnotatedString = buildAnnotatedString {
    listOf(Color(0xFF283244), K.red, K.amber, K.yellow, K.green, K.teal, K.arch, K.magenta)
        .forEachIndexed { idx, c ->
            withStyle(SpanStyle(color = c)) { append("███") }
            if (idx < 7) append(" ")
        }
}

private fun neofetchLines(ctx: Context, session: TerminalSession, wide: Boolean): List<AnnotatedString> {
    val specs = buildSysSpecs(ctx, session)
    val header = buildAnnotatedString {
        withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append("kith") }
        withStyle(SpanStyle(color = K.dim)) { append("@") }
        withStyle(SpanStyle(color = K.amber, fontWeight = FontWeight.Bold)) { append("android") }
    }
    val divider = styledLine("────────────────────────────", K.muted)
    val specLines = specs.map { (k, v) ->
        buildAnnotatedString {
            withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k.padEnd(8)) }
            withStyle(SpanStyle(color = K.text)) { append(v) }
        }
    }
    val out = mutableListOf<AnnotatedString>()
    if (wide) {
        val right = mutableListOf<AnnotatedString>().apply {
            add(header)
            add(divider)
            addAll(specLines)
            add(AnnotatedString(""))
            add(paletteSwatchLine())
        }
        val count = maxOf(KITSUNE_ART.size, right.size)
        for (i in 0 until count) {
            val left = KITSUNE_ART.getOrNull(i) ?: " ".repeat(KITSUNE_ART.first().length)
            val r = right.getOrNull(i) ?: AnnotatedString("")
            out.add(buildAnnotatedString {
                withStyle(SpanStyle(color = artColor(i.coerceAtMost(KITSUNE_ART.lastIndex), KITSUNE_ART.size))) {
                    append(left)
                }
                append("   ")
                append(r)
            })
        }
    } else {
        out.addAll(kitsuneLines())
        out.add(AnnotatedString(""))
        out.add(header)
        out.add(divider)
        out.addAll(specLines)
        out.add(AnnotatedString(""))
        out.add(paletteSwatchLine())
    }
    return out
}

private val HELP_LINES = listOf(
    "Kith Persistent Android Shell (/system/bin/sh)",
    "───────────────────────────────────────────────",
    "help       Show this command reference",
    "neofetch   System specs with Kitsune ASCII art",
    "sysinfo    Compact device specs & capabilities",
    "art        Show shaded Kitsune crest",
    "banner     Show KITH wordmark",
    "clear      Clear output buffer",
    "exit       Close current tab",
    "",
    "Tip: Use Tab to autocomplete commands & paths.",
    "All other commands execute in a live /system/bin/sh."
)

private fun tabComplete(input: String, cwdPath: String): String {
    if (input.isBlank()) return input
    val parts = input.split(" ")
    val token = parts.lastOrNull() ?: return input
    val prefix = if (parts.size > 1) input.dropLast(token.length) else ""

    if (parts.size == 1 && !token.contains("/")) {
        val match = BUILTIN_COMMANDS.firstOrNull { it.startsWith(token) }
        if (match != null) return "$match "
    }

    val dir = File(cwdPath)
    val candidates = runCatching {
        val (searchDir, namePrefix) = if (token.contains("/")) {
            val slash = token.lastIndexOf("/")
            val d = token.substring(0, slash + 1)
            val p = token.substring(slash + 1)
            File(if (d.startsWith("/")) d else "$cwdPath/$d") to p
        } else {
            dir to token
        }
        val matches = searchDir.listFiles()?.filter { it.name.startsWith(namePrefix, ignoreCase = false) }
            ?.sortedBy { it.name } ?: emptyList()
        if (matches.isNotEmpty()) {
            val m = matches.first()
            val dirPart = if (token.contains("/")) token.substring(0, token.lastIndexOf("/") + 1) else ""
            prefix + dirPart + m.name + if (m.isDirectory) "/" else " "
        } else null
    }.getOrNull()

    return candidates ?: input
}

@Composable
fun TerminalContent(
    isDesktop: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val accent = LocalKithAccent.current
    val imeVisible = rememberImeVisible()

    val sessions = remember {
        mutableStateListOf<TerminalSession>().apply {
            add(TerminalSession(ctx, title = "sh #1"))
        }
    }
    var activeIndex by remember { mutableIntStateOf(0) }
    val active = sessions.getOrNull(activeIndex) ?: sessions.first()

    val history = remember { mutableStateListOf<String>().apply { addAll(KithPrefs.loadTerminalHistory(ctx)) } }
    var hIdx by remember { mutableIntStateOf(-1) }
    var input by remember { mutableStateOf("") }
    var fontSp by remember { mutableFloatStateOf(if (isDesktop) 12f else 11.5f) }
    var interactiveMode by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }

    LaunchedEffect(active.id) {
        if (active.lines.isEmpty()) {
            val welcome = if (isDesktop) compactWelcomeLines(ctx, active) else buildList {
                addAll(neofetchLines(ctx, active, wide = false))
                add(AnnotatedString(""))
                add(styledLine(shellCapabilitySummary(), K.dim))
            }
            active.start(welcome)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sessions.forEach { it.dispose() }
        }
    }

    // Keep latest output visible when lines arrive OR when the keyboard opens!
    LaunchedEffect(active.lines.size, active.id, imeVisible) {
        if (active.lines.isNotEmpty()) {
            listState.scrollToItem(active.lines.lastIndex)
        }
    }
    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focus.requestFocus() }
    }

    fun pushHistory(cmd: String) {
        if (cmd.isNotBlank() && (history.isEmpty() || history.last() != cmd)) {
            history.add(cmd)
            if (history.size > 80) history.removeAt(0)
            KithPrefs.saveTerminalHistory(ctx, history)
        }
    }

    fun newTab() {
        val nextNum = sessions.size + 1
        sessions.add(TerminalSession(ctx, title = "sh #$nextNum"))
        activeIndex = sessions.lastIndex
    }

    fun closeTab(index: Int) {
        if (sessions.size <= 1) {
            onClose()
            return
        }
        val removed = sessions.removeAt(index)
        removed.dispose()
        activeIndex = activeIndex.coerceIn(0, sessions.lastIndex)
    }

    fun submit() {
        val raw = input
        input = ""
        hIdx = -1
        if (interactiveMode) {
            active.appendStyled("» $raw", K.textSecondary)
            active.sendRawInput("$raw\n")
            return
        }
        val cmd = raw.trim()
        if (cmd.isNotEmpty()) pushHistory(cmd)

        when (cmd) {
            "clear" -> active.clear()
            "help" -> {
                active.appendPrompt(cmd)
                HELP_LINES.forEach { active.appendStyled(it, K.textSecondary) }
            }
            "neofetch", "fastfetch" -> {
                active.appendPrompt(cmd)
                neofetchLines(ctx, active, isDesktop).forEach { active.appendAnnotated(it) }
            }
            "art" -> {
                active.appendPrompt(cmd)
                kitsuneLines().forEach { active.appendAnnotated(it) }
            }
            "banner" -> {
                active.appendPrompt(cmd)
                wordmarkLines().forEach { active.appendAnnotated(it) }
            }
            "sysinfo" -> {
                active.appendPrompt(cmd)
                buildSysSpecs(ctx, active).forEach { (k, v) ->
                    active.appendAnnotated(buildAnnotatedString {
                        withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k.padEnd(8)) }
                        withStyle(SpanStyle(color = K.text)) { append(v) }
                    })
                }
                active.appendStyled(shellCapabilitySummary(), K.dim)
            }
            "exit" -> closeTab(activeIndex)
            else -> active.sendCommand(raw)
        }
    }

    val mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = fontSp.sp,
        lineHeight = (fontSp * 1.40f).sp
    )

    Column(modifier = modifier.fillMaxSize().background(K.termBg)) {
        // Slim Single M3 Tab & Action Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = if (imeVisible) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            sessions.forEachIndexed { idx, sess ->
                val isSelected = idx == activeIndex
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) cs.primaryContainer else cs.surfaceContainerHigh)
                        .clickable { activeIndex = idx }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (sess.alive) K.green else K.red)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        sess.title,
                        color = if (isSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (sessions.size > 1) {
                        Spacer(Modifier.width(6.dp))
                        KGlyph(
                            KIcon.CLOSE,
                            color = cs.onSurfaceVariant,
                            size = 10.dp,
                            modifier = Modifier.clickable { closeTab(idx) }
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(cs.surfaceContainerHigh)
                    .clickable { newTab() },
                contentAlignment = Alignment.Center
            ) {
                KGlyph(KIcon.PLUS, color = cs.onSurface, size = 13.dp)
            }
            Spacer(Modifier.width(6.dp))
            TermActionChip(if (interactiveMode) "Raw" else "Shell", active = interactiveMode) {
                interactiveMode = !interactiveMode
            }
            TermActionChip("^C") { active.interruptAndRestart() }
            TermActionChip("^D") { active.sendEof() }
            TermActionChip("Copy") {
                clipboard.setText(AnnotatedString(active.dumpPlainText()))
                Toast.makeText(ctx, "Copied output", Toast.LENGTH_SHORT).show()
            }
            TermActionChip("A−") { if (fontSp > 9f) fontSp -= 1f }
            TermActionChip("A+") { if (fontSp < 18f) fontSp += 1f }
        }
        HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)

        // Terminal Viewport
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { runCatching { focus.requestFocus() } }
        ) {
            val estCols = (maxWidth.value / (fontSp * 0.62f)).toInt().coerceIn(28, 220)
            val estRows = (maxHeight.value / (fontSp * 1.42f)).toInt().coerceIn(6, 120)
            LaunchedEffect(estCols, estRows, active.id) {
                active.resize(estCols, estRows)
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
            ) {
                items(active.lines.size) { idx ->
                    SelectionContainer {
                        Text(active.lines[idx], style = mono, softWrap = false)
                    }
                }
            }
        }

        // Tactile Material 3 Accessory Keycap Strip (directly above input)
        HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Tab", "↑", "↓", "|", "/", "~", "-", "&&", "ls -la", "neofetch", "sysinfo", "clear").forEach { key ->
                val isMacro = key in setOf("ls -la", "neofetch", "sysinfo", "clear")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isMacro) cs.surfaceContainerHighest else cs.surfaceContainerHigh)
                        .border(0.5.dp, cs.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable {
                            when (key) {
                                "Tab" -> input = tabComplete(input, active.cwdPath)
                                "↑" -> if (history.isNotEmpty()) {
                                    hIdx = if (hIdx == -1) history.lastIndex else maxOf(0, hIdx - 1)
                                    input = history[hIdx]
                                }
                                "↓" -> if (hIdx != -1) {
                                    if (hIdx < history.lastIndex) {
                                        hIdx++
                                        input = history[hIdx]
                                    } else {
                                        hIdx = -1
                                        input = ""
                                    }
                                }
                                "ls -la", "neofetch", "sysinfo", "clear" -> {
                                    input = key
                                    submit()
                                }
                                else -> input += key
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        key,
                        color = if (key == "Tab") cs.primary else cs.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = if (key == "Tab" || isMacro) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }

        // Material 3 Command Composer Pill directly above keyboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cs.surfaceContainerHigh)
                    .border(
                        width = 0.8.dp,
                        color = if (active.lastExit != 0 && input.isEmpty()) cs.error.copy(alpha = 0.6f) else cs.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (interactiveMode) "stdin » " else "${active.shortCwd()} ❯ ",
                    color = if (interactiveMode) K.amber else K.green,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (input.isEmpty()) {
                        Text(
                            if (interactiveMode) "Send raw input…" else "Type command…",
                            color = K.muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        textStyle = mono.copy(color = cs.onSurface, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(accent.primary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrect = false,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    )
                }
                if (active.lastExit != 0 && input.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(cs.error.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            "exit ${active.lastExit}",
                            color = cs.error,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (imeVisible) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cs.surfaceContainerHighest)
                        .clickable {
                            keyboard?.hide()
                            focusManager.clearFocus()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Hide", color = cs.onSurfaceVariant, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cs.primary)
                    .clickable { submit() }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Run",
                    color = cs.onPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun TermActionChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) cs.primaryContainer else cs.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            label,
            color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
    }
}
