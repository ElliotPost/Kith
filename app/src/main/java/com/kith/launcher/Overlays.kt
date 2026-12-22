package com.kith.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    wallpaperConfig: WallpaperConfig,
    reduceMotion: Boolean,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalKithAccent.current
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(KMotion.intDuration(reduceMotion, 460)),
        label = "setup_alpha"
    )
    val rise by animateFloatAsState(
        targetValue = if (appeared) 0f else 26f,
        animationSpec = KMotion.springWindow(reduceMotion),
        label = "setup_rise"
    )

    Box(Modifier.fillMaxSize()) {
        KithWallpaper(config = wallpaperConfig, reduceMotion = reduceMotion)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 430.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        translationY = rise
                    }
                    .kithGlass(radius = 26.dp, fill = K.glassDark, borderAlpha = 0.24f)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KithAppTile(size = 76.dp)
                Spacer(Modifier.height(18.dp))
                Text(
                    "Welcome to Kith",
                    color = K.text,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Material 3 desktop in landscape.\nClean, focused launcher in portrait.",
                    color = K.textSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(22.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SetupStep("1", "Tap Set as Default Home below.")
                    SetupStep("2", "Choose Kith from the system list.")
                    SetupStep("3", "Press Home anytime to enter your workspace.")
                }
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(accent.primary, accent.soft)))
                        .springClickable(haptic = true) {
                            try {
                                ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                            } catch (_: ActivityNotFoundException) {
                                ctx.startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Set as Default Home", color = Color(0xFF0C0E14), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .springClickable(onClick = onDone),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Continue to Kith", color = K.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SetupStep(index: String, text: String) {
    val accent = LocalKithAccent.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accent.primary.copy(alpha = 0.16f))
                .border(1.dp, accent.primary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(index, color = accent.soft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, color = K.text, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

// ---------------------------------------------------------------------------
// Spotlight Command Palette
// ---------------------------------------------------------------------------

private sealed class SpotResult {
    data class BuiltIn(val kind: AppKind, val subtitle: String) : SpotResult()
    data class Installed(val entry: AppEntry) : SpotResult()
    data class Action(val title: String, val subtitle: String, val icon: KIcon, val run: () -> Unit) : SpotResult()
}

@Composable
fun SpotlightOverlay(
    visible: Boolean,
    apps: List<AppEntry>,
    reduceMotion: Boolean,
    onOpenBuiltIn: (AppKind) -> Unit,
    onChangeWallpaper: () -> Unit,
    onCycleLayout: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalKithAccent.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(KMotion.intDuration(reduceMotion, 170))) +
            scaleIn(initialScale = 0.94f, animationSpec = KMotion.springSnappy(reduceMotion)),
        exit = fadeOut(tween(KMotion.intDuration(reduceMotion, 120))) +
            scaleOut(targetScale = 0.96f, animationSpec = KMotion.springSnappy(reduceMotion))
    ) {
        var query by remember { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(80)
            runCatching { focus.requestFocus() }
        }

        val results = remember(query, apps) {
            val q = query.trim().lowercase()
            val list = mutableListOf<SpotResult>()
            val builtins = listOf(
                SpotResult.BuiltIn(AppKind.ROOT, "Browse & manage device files"),
                SpotResult.BuiltIn(AppKind.CODE, "Syntax-highlighted code editor"),
                SpotResult.BuiltIn(AppKind.TERM, "Persistent shell with Kitsune ASCII art"),
                SpotResult.BuiltIn(AppKind.SETTINGS, "Wallpaper import, themes, layout & motion"),
                SpotResult.BuiltIn(AppKind.ABOUT, "Device specs & open-source info")
            )
            val actions = listOf(
                SpotResult.Action("Cycle Wallpaper Theme", "Switch Sequoia / Kitsune / Aurora / Obsidian", KIcon.SPARK) {
                    onChangeWallpaper(); onDismiss()
                },
                SpotResult.Action("Switch Interface Mode", "Auto / Desktop / Phone", KIcon.SLIDERS) {
                    onCycleLayout(); onDismiss()
                }
            )
            list.addAll(builtins.filter { q.isEmpty() || it.kind.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) })
            list.addAll(actions.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) })
            list.addAll(
                apps.filter { q.isEmpty() || it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
                    .take(if (q.isEmpty()) 6 else 18)
                    .map { SpotResult.Installed(it) }
            )
            list
        }

        val imeVisible = rememberImeVisible()
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .systemBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = if (imeVisible) 10.dp else 40.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(cs.surfaceContainerHigh)
                    .border(0.5.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (imeVisible) 10.dp else 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KGlyph(KIcon.SEARCH, color = cs.onSurfaceVariant, size = 19.dp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search apps, tools, actions…", color = K.muted, fontSize = 14.5.sp)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = cs.onSurface, fontSize = 14.5.sp),
                            cursorBrush = SolidColor(cs.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus)
                        )
                    }
                    if (query.isNotEmpty()) {
                        KGlyph(KIcon.CLOSE, color = cs.onSurfaceVariant, size = 16.dp, modifier = Modifier.clickable { query = "" })
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceContainerHighest)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Close", color = cs.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outlineVariant))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = if (imeVisible) 240.dp else 360.dp),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (results.isEmpty()) {
                        item {
                            Text("No results for \"$query\"", color = K.dim, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                        }
                    }
                    items(results) { item ->
                        when (item) {
                            is SpotResult.BuiltIn -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onOpenBuiltIn(item.kind)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BuiltInIcon(item.kind, 32.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.kind.title, color = K.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(item.subtitle, color = K.dim, fontSize = 11.sp)
                                }
                                Text("Kith", color = K.muted, fontSize = 10.sp)
                            }
                            is SpotResult.Action -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { item.run() }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(accent.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    KGlyph(item.icon, color = accent.soft, size = 16.dp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = K.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(item.subtitle, color = K.dim, fontSize = 11.sp)
                                }
                                Text("Action", color = K.muted, fontSize = 10.sp)
                            }
                            is SpotResult.Installed -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        ctx.packageManager.getLaunchIntentForPackage(item.entry.pkg)?.let {
                                            ctx.startActivity(it)
                                        }
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    item.entry.icon,
                                    contentDescription = item.entry.label,
                                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.entry.label, color = K.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.entry.pkg, color = K.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("App", color = K.muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuiltInIcon(kind: AppKind, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    when (kind) {
        AppKind.ROOT -> RootfileSquircle(size, modifier)
        AppKind.CODE -> CodehubSquircle(size, modifier)
        AppKind.TERM -> TerminalSquircle(size, modifier)
        AppKind.SETTINGS -> SettingsSquircle(size, modifier)
        AppKind.ABOUT -> KithAppTile(modifier, size)
    }
}

// ---------------------------------------------------------------------------
// Settings Content: Custom Wallpaper Import, Crop/Zoom/Pan/Scrim, Accents
// ---------------------------------------------------------------------------

@Composable
fun SettingsContent(
    wallpaperConfig: WallpaperConfig,
    accent: AccentPreset,
    layoutMode: LayoutMode,
    reduceMotion: Boolean,
    showDesktopWidget: Boolean,
    onWallpaperConfig: (WallpaperConfig) -> Unit,
    onAccent: (AccentPreset) -> Unit,
    onLayoutMode: (LayoutMode) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onDesktopWidget: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importing = true
                val res = WallpaperStore.importFromUri(ctx, uri)
                importing = false
                res.onSuccess { savedPath ->
                    onWallpaperConfig(
                        wallpaperConfig.copy(
                            useCustom = true,
                            customPath = savedPath,
                            zoom = 1f,
                            panX = 0f,
                            panY = 0f
                        )
                    )
                    Toast.makeText(ctx, "Custom wallpaper imported", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(ctx, "Import failed: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E131D))
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Live Wallpaper Preview & Custom Import
        SettingsGroup("WALLPAPER & PERSONALIZATION") {
            // Live interactive preview box (drag inside to pan custom image!)
            val latestCfg by rememberUpdatedState(wallpaperConfig)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(12.dp))
                    .pointerInput(wallpaperConfig.useCustom, wallpaperConfig.zoom) {
                        if (wallpaperConfig.useCustom && wallpaperConfig.zoom > 1.01f) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val c = latestCfg
                                val nx = (c.panX + drag.x / (size.width * 0.45f)).coerceIn(-1f, 1f)
                                val ny = (c.panY + drag.y / (size.height * 0.45f)).coerceIn(-1f, 1f)
                                onWallpaperConfig(c.copy(panX = nx, panY = ny))
                            }
                        }
                    }
            ) {
                KithWallpaper(config = wallpaperConfig, reduceMotion = reduceMotion)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        when {
                            importing -> "Importing…"
                            wallpaperConfig.useCustom && wallpaperConfig.zoom > 1.01f -> "Custom · Drag preview to pan"
                            wallpaperConfig.useCustom -> "Custom Wallpaper"
                            else -> "${wallpaperConfig.preset.label} Theme"
                        },
                        color = K.text,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Preset theme swatches
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WallpaperPreset.entries.forEach { preset ->
                    val selected = !wallpaperConfig.useCustom && preset == wallpaperConfig.preset
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent.primary else K.glassBorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .springClickable { onWallpaperConfig(wallpaperConfig.copy(preset = preset, useCustom = false)) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.linearGradient(listOf(preset.top, preset.orbA.copy(0.75f), preset.orbB.copy(0.65f))))
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(preset.label, color = if (selected) K.text else K.dim, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Import & Reset Custom Wallpaper buttons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.primary.copy(alpha = 0.18f))
                        .border(1.dp, accent.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .springClickable(enabled = !importing) { picker.launch(arrayOf("image/*")) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (importing) "Importing…" else "Import from Gallery",
                        color = accent.soft,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!wallpaperConfig.customPath.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(10.dp))
                            .springClickable {
                                WallpaperStore.clearCustom(ctx)
                                onWallpaperConfig(
                                    wallpaperConfig.copy(
                                        useCustom = false,
                                        customPath = null,
                                        zoom = 1f,
                                        panX = 0f,
                                        panY = 0f
                                    )
                                )
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Remove", color = K.red, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Fine-grained framing controls when using a custom wallpaper
            if (wallpaperConfig.useCustom) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    WallpaperScaleMode.entries.forEach { mode ->
                        val active = wallpaperConfig.scaleMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) accent.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                                .border(1.dp, if (active) accent.primary.copy(alpha = 0.5f) else K.glassBorderSubtle, RoundedCornerShape(8.dp))
                                .springClickable { onWallpaperConfig(wallpaperConfig.copy(scaleMode = mode)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, color = if (active) K.text else K.dim, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .springClickable { onWallpaperConfig(wallpaperConfig.copy(zoom = 1f, panX = 0f, panY = 0f)) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Reset", color = K.textSecondary, fontSize = 11.5.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                WallpaperSlider("Zoom", "${"%.2f".format(wallpaperConfig.zoom)}×", wallpaperConfig.zoom, 1f..2.6f, accent.primary) {
                    onWallpaperConfig(wallpaperConfig.copy(zoom = it))
                }
                WallpaperSlider("Dim / Scrim", "${(wallpaperConfig.scrim * 100).toInt()}%", wallpaperConfig.scrim, 0f..0.72f, accent.primary) {
                    onWallpaperConfig(wallpaperConfig.copy(scrim = it))
                }
            }
        }

        // Accent color picker
        SettingsGroup("ACCENT COLOR") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPreset.entries.forEach { preset ->
                    val selected = preset == accent
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                            .springClickable { onAccent(preset) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(preset.primary)
                                .border(if (selected) 2.dp else 0.dp, Color.White, CircleShape)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(preset.label, color = if (selected) K.text else K.muted, fontSize = 9.5.sp, maxLines = 1)
                    }
                }
            }
        }

        // Interface style switcher
        SettingsGroup("INTERFACE MODE") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LayoutMode.entries.forEach { mode ->
                    val active = mode == layoutMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) accent.primary.copy(alpha = 0.24f) else Color.Transparent)
                            .border(1.dp, if (active) accent.primary.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(8.dp))
                            .springClickable { onLayoutMode(mode) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(mode.label, color = if (active) K.text else K.dim, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Auto displays the Desktop workspace on landscape screens & tablets and the clean Phone UI in portrait.",
                color = K.muted,
                fontSize = 11.sp
            )
        }

        // Experience toggles
        SettingsGroup("EXPERIENCE") {
            SettingToggleRow(
                title = "Reduce Motion",
                subtitle = "Use crisp fades instead of ambient drift & spring bounces",
                checked = reduceMotion,
                accentColor = accent.primary,
                onChecked = onReduceMotion
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.glassBorderSubtle))
            SettingToggleRow(
                title = "Desktop Status Widget",
                subtitle = "Show the clock & device glance card on the desktop canvas",
                checked = showDesktopWidget,
                accentColor = accent.primary,
                onChecked = onDesktopWidget
            )
        }

        // System link
        SettingsGroup("SYSTEM") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                        } catch (_: ActivityNotFoundException) {
                            ctx.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Default Home App", color = K.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (isDefaultHome(ctx)) "Kith is your active Home launcher" else "Open Android settings to select Kith",
                        color = K.dim,
                        fontSize = 11.sp
                    )
                }
                KGlyph(KIcon.CHEVRON_RIGHT, color = K.muted, size = 15.dp)
            }
        }
    }
}

@Composable
private fun WallpaperSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = K.textSecondary, fontSize = 11.sp)
            Text(valueText, color = K.dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            color = K.muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.9.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            content = content
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onChecked: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = K.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = K.dim, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = K.textSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

// ---------------------------------------------------------------------------
// About Kith
// ---------------------------------------------------------------------------

@Composable
fun AboutContent(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val mem = remember { readMemory(ctx) }
    val sto = remember { readStorage() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E131D))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        KithAppTile(size = 84.dp)
        Spacer(Modifier.height(14.dp))
        Text("Kith", color = K.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        Text("Version 2.0 · Open Source", color = K.dim, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, K.glassBorderSubtle, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AboutSpec("Device", deviceSummary())
            AboutSpec("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            AboutSpec("Arch", Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64")
            AboutSpec("Memory", "${formatBytes(mem.usedBytes)} / ${formatBytes(mem.totalBytes)}")
            AboutSpec("Storage", "${formatBytes(sto.usedBytes)} / ${formatBytes(sto.totalBytes)}")
            AboutSpec("Uptime", formatUptime())
            AboutSpec("Shell", "Persistent /system/bin/sh")
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Dual-mode Material 3 Android launcher pairing a focused desktop workspace in landscape with a clean phone experience in portrait.",
            color = K.muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            modifier = Modifier.widthIn(max = 360.dp)
        )
    }
}

@Composable
private fun AboutSpec(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = K.dim, fontSize = 12.sp, modifier = Modifier.width(82.dp))
        Text(value, color = K.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
    }
}
