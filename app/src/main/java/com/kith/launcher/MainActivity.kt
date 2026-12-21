package com.kith.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { KithRoot() }
    }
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

@Composable
fun KithRoot() {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val isHome = remember(tick) { isDefaultHome(ctx) }
    var skipped by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var drawer by remember { mutableStateOf(false) }
    var pendingPy by remember { mutableStateOf<String?>(null) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var pins by remember { mutableStateOf(loadPins(ctx)) }
    LaunchedEffect(tick) { apps = withContext(Dispatchers.Default) { loadApps(ctx) } }

    BackHandler(enabled = open != null || drawer) {
        if (drawer) drawer = false else open = null
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(K.bg, K.bg2)))) {
        if (!isHome && !skipped) {
            SetupScreen(onSkip = { skipped = true })
        } else {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                MenuBar(open)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Desktop()
                    when (open) {
                        "root" -> RootfileApp(
                            onClose = { open = null },
                            onOpenPy = { pendingPy = it; open = "code" }
                        )
                        "code" -> CodehubApp(initialPath = pendingPy, onClose = { open = null; pendingPy = null })
                        "term" -> TerminalApp(onClose = { open = null })
                    }
                    if (drawer) Launchpad(apps, pins, onPin = { pins = togglePin(ctx, pins, it) }, onClose = { drawer = false })
                }
                Dock(open, pins.mapNotNull { p -> apps.find { it.pkg == p } }, onOpen = { open = it; drawer = false }, onApps = { drawer = !drawer })
            }
        }
    }
}

@Composable
fun SetupScreen(onSkip: () -> Unit) {
    val ctx = LocalContext.current
    val mono = FontFamily.Monospace
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("kith", color = K.arch, fontSize = 38.sp, fontFamily = mono, fontWeight = FontWeight.Bold)
        Text("one-time setup", color = K.dim, fontSize = 14.sp, fontFamily = mono)
        Spacer(Modifier.height(28.dp))
        listOf(
            "1" to "Tap \"Open settings\" below.",
            "2" to "Choose Kith as your Home app.\nHuawei: Settings > Apps > Default apps > Home screen.",
            "3" to "Press the Home button. Done."
        ).forEach { (n, t) ->
            Row(Modifier.padding(bottom = 16.dp)) {
                Text("[$n]", color = K.orange, fontFamily = mono, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Text(t, color = K.text, fontFamily = mono, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                } catch (e: ActivityNotFoundException) {
                    ctx.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = K.arch)
        ) { Text("Open settings", fontFamily = mono) }
        Spacer(Modifier.height(10.dp))
        Text(
            "skip for now",
            color = K.dim, fontFamily = mono, fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onSkip).padding(8.dp)
        )
    }
}

fun batteryPct(c: Context): Int {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0
    val l = i.getIntExtra("level", -1)
    val s = i.getIntExtra("scale", 100)
    return if (l < 0) 0 else l * 100 / s
}

@Composable
fun MenuBar(open: String?) {
    val ctx = LocalContext.current
    val now by produceState(initialValue = Date()) { while (true) { delay(10_000); value = Date() } }
    val battery = remember(now) { batteryPct(ctx) }
    val appName = when (open) { "root" -> "Rootfile"; "code" -> "Codehub"; "term" -> "Terminal"; else -> "Desktop" }
    Row(
        Modifier.fillMaxWidth().height(30.dp).background(Color(0x66000000)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("◆", color = K.arch, fontSize = 13.sp)
        Spacer(Modifier.width(10.dp))
        Text("Kith", color = K.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(14.dp))
        Text(appName, color = K.dim, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(
            "$battery%   " + SimpleDateFormat("EEE d MMM  HH:mm", Locale.getDefault()).format(now),
            color = K.text, fontSize = 12.sp
        )
    }
}

@Composable
fun Desktop() {
    val up by produceState(initialValue = SystemClock.elapsedRealtime()) {
        while (true) { delay(30_000); value = SystemClock.elapsedRealtime() }
    }
    val mins = up / 60000
    val rows = listOf(
        "OS" to "Kith 1.0 · Android ${Build.VERSION.RELEASE}",
        "Host" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Kernel" to (System.getProperty("os.version") ?: "linux"),
        "Uptime" to "${mins / 60}h ${mins % 60}m",
        "Shell" to "kith-sh",
        "WM" to "Kith Desktop"
    )
    val mono = FontFamily.Monospace
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 26.dp)) {
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append("kith") }
            withStyle(SpanStyle(color = K.dim)) { append("@") }
            withStyle(SpanStyle(color = K.orange, fontWeight = FontWeight.Bold)) { append("android") }
        }, fontFamily = mono, fontSize = 14.sp)
        Text("─────────────", color = K.dim, fontFamily = mono, fontSize = 14.sp)
        rows.forEach { (k, v) ->
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = K.arch, fontWeight = FontWeight.Bold)) { append(k.padEnd(8)) }
                withStyle(SpanStyle(color = K.text)) { append(v) }
            }, fontFamily = mono, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(K.red, K.orange, K.yellow, K.green, K.lime, K.arch, K.magenta, K.text).forEach {
                Box(Modifier.size(18.dp).background(it))
            }
        }
    }
}

@Composable
fun Dock(open: String?, pinned: List<AppEntry>, onOpen: (String) -> Unit, onApps: () -> Unit) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 4.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0x33FFFFFF)).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockIcon("📁", Color(0xFF0078D4), open == "root") { onOpen("root") }
            DockIcon("{ }", Color(0xFF1E1E1E), open == "code") { onOpen("code") }
            DockIcon(">_", Color(0xFF14181F), open == "term") { onOpen("term") }
            DockIcon("▦", Color(0xFF3B4252), false, onApps)
            if (pinned.isNotEmpty()) Box(Modifier.width(1.dp).height(36.dp).background(Color(0x44FFFFFF)))
            pinned.forEach { a ->
                Image(
                    a.icon, contentDescription = a.label,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).clickable {
                        ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) }
                    }
                )
            }
        }
    }
}

@Composable
fun DockIcon(glyph: String, bg: Color, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
            Text(glyph, color = Color.White, fontSize = 17.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (active) Color.White else Color.Transparent))
    }
}

fun loadPins(c: Context): List<String> =
    (c.getSharedPreferences("kith", Context.MODE_PRIVATE).getString("pins", "") ?: "").split(",").filter { it.isNotEmpty() }

fun togglePin(c: Context, cur: List<String>, pkg: String): List<String> {
    val n = if (pkg in cur) cur - pkg else (cur + pkg).takeLast(2)
    c.getSharedPreferences("kith", Context.MODE_PRIVATE).edit().putString("pins", n.joinToString(",")).apply()
    return n
}

class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap)

fun loadApps(c: Context): List<AppEntry> {
    val pm = c.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm).toBitmap(128, 128).asImageBitmap()) }
        .sortedBy { it.label.lowercase() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Launchpad(apps: List<AppEntry>, pins: List<String>, onPin: (String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val mono = FontFamily.Monospace
    Column(Modifier.fillMaxSize().background(Color(0xEE0B0E14)).padding(16.dp)) {
        BasicTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            textStyle = TextStyle(color = K.text, fontFamily = mono, fontSize = 15.sp),
            cursorBrush = SolidColor(K.arch),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x22FFFFFF)).padding(12.dp)) {
                    if (q.isEmpty()) Text("search apps", color = K.dim, fontFamily = mono, fontSize = 15.sp)
                    inner()
                }
            }
        )
        Text("long-press an app to pin it to the dock (max 2)", color = K.dim, fontSize = 11.sp, fontFamily = mono, modifier = Modifier.padding(vertical = 8.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(4), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }) { a ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) }
                            onClose()
                        },
                        onLongClick = { onPin(a.pkg) }
                    )
                ) {
                    Image(a.icon, contentDescription = a.label, modifier = Modifier.size(52.dp))
                    Text((if (a.pkg in pins) "📌 " else "") + a.label, color = K.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun MacWindow(title: String, bg: Color, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(10.dp)
            .clip(RoundedCornerShape(12.dp)).background(bg)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
    ) {
        Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(K.red))
            }
            Box(Modifier.size(12.dp).clip(CircleShape).background(K.yellow))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(12.dp).clip(CircleShape).background(K.lime))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(title, color = K.dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
            }
            Spacer(Modifier.width(48.dp))
        }
        content()
    }
}
