package com.kith.launcher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean Material 3 Mobile Launcher for portrait phones and tablets.
 * Full-bleed opaque app surfaces with zero overlapping bottom bar clutter.
 */
@Composable
fun MobileShell(
    apps: List<AppEntry>,
    pins: List<String>,
    wallpaperConfig: WallpaperConfig,
    accent: AccentPreset,
    layoutMode: LayoutMode,
    reduceMotion: Boolean,
    showDesktopWidget: Boolean,
    activeApp: AppKind?,
    activeCodePath: String?,
    drawerOpen: Boolean,
    onTogglePin: (String) -> Unit,
    onOpenApp: (AppKind, String?) -> Unit,
    onCloseApp: () -> Unit,
    onToggleDrawer: (Boolean) -> Unit,
    onOpenSpotlight: () -> Unit,
    onWallpaperConfig: (WallpaperConfig) -> Unit,
    onAccent: (AccentPreset) -> Unit,
    onLayoutMode: (LayoutMode) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onDesktopWidget: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val imeVisible = rememberImeVisible()

    val now by produceState(initialValue = Date()) {
        while (true) {
            delay(10_000)
            value = Date()
        }
    }
    val battery = remember(now) { readBattery(ctx) }
    val mem = remember(now) { readMemory(ctx) }
    val sto = remember(now) { readStorage() }
    val pinnedApps = remember(pins, apps) { pins.mapNotNull { p -> apps.find { it.pkg == p } } }

    val showBottomNav = activeApp == null && !drawerOpen && !imeVisible

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        // Home Screen Canvas
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Minimal Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenApp(AppKind.ABOUT, null) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KithLogoMark(size = 20.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Kith", color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    BatteryPill(battery)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
                            .clickable { onOpenApp(AppKind.SETTINGS, null) },
                        contentAlignment = Alignment.Center
                    ) {
                        KGlyph(KIcon.SLIDERS, color = cs.onSurface, size = 16.dp)
                    }
                }

                // Editorial Pixel-inspired Clock & Glance Card
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                        color = cs.onSurface,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-2.4).sp
                    )
                    Text(
                        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now),
                        color = cs.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(22.dp))
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cs.surfaceContainerLow.copy(alpha = 0.86f),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            GlanceBar("Battery", "${battery.pct}%", battery.pct / 100f, if (battery.pct < 20) K.red else K.green, Modifier.weight(1f))
                            GlanceBar("RAM", "${(mem.fraction * 100).roundToInt()}%", mem.fraction, cs.primary, Modifier.weight(1f))
                            GlanceBar("Storage", "${(sto.fraction * 100).roundToInt()}%", sto.fraction, K.arch, Modifier.weight(1f))
                        }
                    }
                }

                // Clean Workspace Shortcuts + Search Pill + Pinned Favorites
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (showBottomNav) 86.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Pixel-style Search Pill
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = onOpenSpotlight),
                        shape = RoundedCornerShape(25.dp),
                        color = cs.surfaceContainerHigh.copy(alpha = 0.90f),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KGlyph(KIcon.SEARCH, color = cs.onSurfaceVariant, size = 18.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Search apps, tools & actions…", color = cs.onSurfaceVariant, fontSize = 14.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MobileToolTile("Files", KIcon.FOLDER, K.arch) { onOpenApp(AppKind.ROOT, null) }
                        MobileToolTile("Codehub", KIcon.CODE, accent.primary) { onOpenApp(AppKind.CODE, null) }
                        MobileToolTile("Terminal", KIcon.TERMINAL, K.green) { onOpenApp(AppKind.TERM, null) }
                        MobileToolTile("Apps", KIcon.GRID, K.magenta) { onToggleDrawer(true) }
                    }

                    if (pinnedApps.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cs.surfaceContainerLow.copy(alpha = 0.84f),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                pinnedApps.forEach { a ->
                                    Column(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .springClickable(haptic = true) {
                                                ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) }
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            a.icon,
                                            contentDescription = a.label,
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            a.label,
                                            color = cs.onSurfaceVariant,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Grounded Material 3 Bottom Navigation Bar (only on Home screen; NEVER overlaps open apps or keyboard!)
        AnimatedVisibility(
            visible = showBottomNav,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 120), easing = KMotion.EmphasizedAccel)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .background(cs.surfaceContainerLow.copy(alpha = 0.96f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    M3NavBarItem(KIcon.HOME, "Home", true) {
                        onCloseApp()
                        onToggleDrawer(false)
                    }
                    M3NavBarItem(KIcon.FOLDER, "Files", false) {
                        onToggleDrawer(false)
                        onOpenApp(AppKind.ROOT, null)
                    }
                    M3NavBarItem(KIcon.CODE, "Code", false) {
                        onToggleDrawer(false)
                        onOpenApp(AppKind.CODE, null)
                    }
                    M3NavBarItem(KIcon.TERMINAL, "Shell", false) {
                        onToggleDrawer(false)
                        onOpenApp(AppKind.TERM, null)
                    }
                }
            }
        }

        // Fullscreen App Drawer Sheet
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 3 }, animationSpec = tween(KMotion.intDuration(reduceMotion, 200), easing = KMotion.EmphasizedDecel)) +
                fadeIn(tween(KMotion.intDuration(reduceMotion, 160))),
            exit = slideOutVertically(targetOffsetY = { it / 3 }, animationSpec = tween(KMotion.intDuration(reduceMotion, 140), easing = KMotion.EmphasizedAccel)) +
                fadeOut(tween(KMotion.intDuration(reduceMotion, 120)))
        ) {
            MobileAppDrawer(
                apps = apps,
                pins = pins,
                onPin = onTogglePin,
                onClose = { onToggleDrawer(false) }
            )
        }

        // Full-bleed Opaque Material 3 App Screen (crystal clear & readable — zero clutter!)
        var lastApp by remember { mutableStateOf(AppKind.ROOT) }
        var lastCodePath by remember { mutableStateOf<String?>(null) }
        if (activeApp != null) {
            lastApp = activeApp
            lastCodePath = activeCodePath
        }
        AnimatedVisibility(
            visible = activeApp != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }, animationSpec = tween(KMotion.intDuration(reduceMotion, 200), easing = KMotion.EmphasizedDecel)) +
                fadeIn(tween(KMotion.intDuration(reduceMotion, 150))),
            exit = slideOutVertically(targetOffsetY = { it / 6 }, animationSpec = tween(KMotion.intDuration(reduceMotion, 140), easing = KMotion.EmphasizedAccel)) +
                fadeOut(tween(KMotion.intDuration(reduceMotion, 110)))
        ) {
            val current = lastApp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cs.surface)
            ) {
                // Clean M3 TopAppBar (slim when keyboard is open so content has maximum room)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (imeVisible) 44.dp else 52.dp)
                        .background(cs.surfaceContainerLow)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCloseApp),
                        contentAlignment = Alignment.Center
                    ) {
                        KGlyph(KIcon.BACK, color = cs.onSurface, size = 19.dp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        current.title,
                        color = cs.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (current) {
                        AppKind.ROOT -> RootfileContent(
                            isDesktop = false,
                            onOpenCode = { path -> onOpenApp(AppKind.CODE, path) }
                        )
                        AppKind.CODE -> CodehubContent(
                            isDesktop = false,
                            initialPath = lastCodePath
                        )
                        AppKind.TERM -> TerminalContent(
                            isDesktop = false,
                            onClose = onCloseApp
                        )
                        AppKind.SETTINGS -> SettingsContent(
                            wallpaperConfig = wallpaperConfig,
                            accent = accent,
                            layoutMode = layoutMode,
                            reduceMotion = reduceMotion,
                            showDesktopWidget = showDesktopWidget,
                            onWallpaperConfig = onWallpaperConfig,
                            onAccent = onAccent,
                            onLayoutMode = onLayoutMode,
                            onReduceMotion = onReduceMotion,
                            onDesktopWidget = onDesktopWidget
                        )
                        AppKind.ABOUT -> AboutContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun GlanceBar(label: String, value: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = cs.onSurfaceVariant, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
            Text(value, color = cs.onSurface, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.05f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(color))
        }
    }
}

@Composable
private fun MobileToolTile(label: String, icon: KIcon, tint: Color, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(74.dp)
            .springClickable(scaleDown = 0.92f, haptic = true, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(18.dp),
            color = cs.surfaceContainerHigh.copy(alpha = 0.90f),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                KGlyph(icon, color = tint, size = 24.dp)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = cs.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun M3NavBarItem(icon: KIcon, label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(72.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(60.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (selected) cs.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            KGlyph(
                icon,
                color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                size = 20.dp
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileAppDrawer(
    apps: List<AppEntry>,
    pins: List<String>,
    onPin: (String) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var q by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("All Apps", color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHigh)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                KGlyph(KIcon.CLOSE, color = cs.onSurface, size = 16.dp)
            }
        }
        Text("Long-press to pin up to 4 favorites", color = cs.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 76.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                val pinned = a.pkg in pins
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = {
                                ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) }
                                onClose()
                            },
                            onLongClick = { onPin(a.pkg) }
                        )
                        .padding(vertical = 4.dp)
                ) {
                    Box {
                        Image(
                            a.icon,
                            contentDescription = a.label,
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(13.dp))
                        )
                        if (pinned) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(cs.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                KGlyph(KIcon.PIN, color = cs.onPrimary, size = 10.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        a.label,
                        color = cs.onSurface,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 4.dp)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KGlyph(KIcon.SEARCH, color = cs.onSurfaceVariant, size = 18.dp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (q.isEmpty()) Text("Search apps…", color = K.dim, fontSize = 14.sp)
                    BasicTextField(
                        value = q,
                        onValueChange = { q = it },
                        singleLine = true,
                        textStyle = TextStyle(color = cs.onSurface, fontSize = 14.sp),
                        cursorBrush = SolidColor(cs.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (q.isNotEmpty()) {
                    KGlyph(KIcon.CLOSE, color = K.dim, size = 16.dp, modifier = Modifier.clickable { q = "" })
                }
            }
        }
    }
}
