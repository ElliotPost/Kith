package com.kith.launcher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Persistent state for a window belonging to a Desktop Workspace Space.
 */
data class DesktopWindowState(
    val kind: AppKind,
    val title: String,
    val xDp: Float,
    val yDp: Float,
    val wDp: Float,
    val hDp: Float,
    val minimized: Boolean = false,
    val maximized: Boolean = false,
    val space: Int = 0,
    val codePath: String? = null,
    val rootSubPath: String? = null
)

private enum class SnapZone { NONE, LEFT, RIGHT, TOP_MAX }

@Composable
fun DesktopShell(
    apps: List<AppEntry>,
    pins: List<String>,
    wallpaperConfig: WallpaperConfig,
    accent: AccentPreset,
    layoutMode: LayoutMode,
    reduceMotion: Boolean,
    showDesktopWidget: Boolean,
    activeSpace: Int,
    windows: List<DesktopWindowState>,
    launchpadOpen: Boolean,
    onSelectSpace: (Int) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenWindow: (AppKind, String?, String?) -> Unit,
    onFocusWindow: (AppKind) -> Unit,
    onCloseWindow: (AppKind) -> Unit,
    onToggleMinimize: (AppKind) -> Unit,
    onToggleMaximize: (AppKind) -> Unit,
    onSnapWindow: (AppKind, String, Float, Float) -> Unit,
    onUpdateBounds: (AppKind, Float, Float, Float, Float) -> Unit,
    onCascadeWindows: (Float, Float) -> Unit,
    onMinimizeAll: () -> Unit,
    onCloseAllWindows: () -> Unit,
    onToggleLaunchpad: (Boolean) -> Unit,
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

    var kithMenuOpen by remember { mutableStateOf(false) }
    var windowMenuOpen by remember { mutableStateOf(false) }
    var controlCenterOpen by remember { mutableStateOf(false) }
    var activeSnapPreview by remember { mutableStateOf(SnapZone.NONE) }

    val now by produceState(initialValue = Date()) {
        while (true) {
            delay(10_000)
            value = Date()
        }
    }
    val battery = remember(now) { readBattery(ctx) }
    val spaceWindows = remember(windows, activeSpace) { windows.filter { it.space == activeSpace } }
    val focusedWin = spaceWindows.lastOrNull { !it.minimized }
    val focusedKind = focusedWin?.kind
    val minimizedInSpace = remember(spaceWindows) { spaceWindows.filter { it.minimized } }

    fun dismissPopovers() {
        kithMenuOpen = false
        windowMenuOpen = false
        controlCenterOpen = false
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        val screenW = maxWidth.value
        val screenH = maxHeight.value
        // Compact landscape = phone rotated horizontally (use slim M3 left Navigation Rail, never a bottom dock)
        val useLeftRail = screenH < 520f
        val hideChromeForIme = imeVisible && useLeftRail

        val topBarH = if (hideChromeForIme) 0f else if (useLeftRail) 34f else 38f
        val railW = if (useLeftRail && !imeVisible) 58f else 0f
        val bottomShelfH = if (!useLeftRail && !imeVisible) 56f else 0f

        val contentW = (screenW - railW).coerceAtLeast(280f)
        val usableH = (screenH - topBarH - bottomShelfH).coerceAtLeast(140f)

        // Tap empty desktop clears menus
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismissPopovers() }
                )
        )

        // Desktop Canvas (clock widget + quick launch tiles — only visible when no window covers it)
        val anyMaximized = spaceWindows.any { !it.minimized && it.maximized }
        AnimatedVisibility(
            visible = !anyMaximized && !imeVisible,
            enter = fadeIn(tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)),
            exit = fadeOut(tween(KMotion.intDuration(reduceMotion, 120), easing = KMotion.EmphasizedAccel)),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = railW.dp, top = topBarH.dp, bottom = bottomShelfH.dp)
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp)) {
                if (showDesktopWidget) {
                    DesktopClockWidget(
                        now = now,
                        battery = battery,
                        compact = useLeftRail,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }

                // Clean Material 3 Quick Launch Grid on desktop right side
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesktopLauncherTile("Files", "Browse storage", KIcon.FOLDER, K.arch) {
                            onOpenWindow(AppKind.ROOT, null, "")
                        }
                        DesktopLauncherTile("Codehub", "Code editor", KIcon.CODE, accent.primary) {
                            onOpenWindow(AppKind.CODE, null, null)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesktopLauncherTile("Terminal", "Android shell", KIcon.TERMINAL, K.green) {
                            onOpenWindow(AppKind.TERM, null, null)
                        }
                        DesktopLauncherTile("Settings", "Themes & UI", KIcon.SLIDERS, K.magenta) {
                            onOpenWindow(AppKind.SETTINGS, null, null)
                        }
                    }
                }
            }
        }

        // Drag-to-edge Snap Preview
        AnimatedVisibility(
            visible = activeSnapPreview != SnapZone.NONE,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(110)),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = railW.dp, top = topBarH.dp, bottom = bottomShelfH.dp)
        ) {
            val previewMod = when (activeSnapPreview) {
                SnapZone.LEFT, SnapZone.RIGHT -> Modifier.fillMaxWidth(0.5f).fillMaxHeight().padding(6.dp)
                else -> Modifier.fillMaxSize().padding(6.dp)
            }
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = previewMod
                        .align(if (activeSnapPreview == SnapZone.RIGHT) Alignment.CenterEnd else Alignment.CenterStart)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.primary.copy(alpha = 0.16f))
                        .border(1.5.dp, accent.primary.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                )
            }
        }

        // Main Workspace Window Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = railW.dp, top = topBarH.dp, bottom = bottomShelfH.dp)
        ) {
            spaceWindows.forEach { win ->
                val isFocused = win.kind == focusedKind && !win.minimized
                M3DesktopWindow(
                    state = win,
                    isFocused = isFocused,
                    contentW = contentW,
                    usableH = usableH,
                    compactIme = hideChromeForIme,
                    reduceMotion = reduceMotion,
                    onFocus = {
                        dismissPopovers()
                        onFocusWindow(win.kind)
                    },
                    onClose = { onCloseWindow(win.kind) },
                    onMinimize = { onToggleMinimize(win.kind) },
                    onMaximize = { onToggleMaximize(win.kind) },
                    onSnapPreview = { activeSnapPreview = it },
                    onSnapCommit = { zone ->
                        activeSnapPreview = SnapZone.NONE
                        when (zone) {
                            SnapZone.LEFT -> onSnapWindow(win.kind, "left", contentW, usableH)
                            SnapZone.RIGHT -> onSnapWindow(win.kind, "right", contentW, usableH)
                            SnapZone.TOP_MAX -> onToggleMaximize(win.kind)
                            SnapZone.NONE -> Unit
                        }
                    },
                    onBoundsChange = { nx, ny, nw, nh -> onUpdateBounds(win.kind, nx, ny, nw, nh) }
                ) {
                    when (win.kind) {
                        AppKind.ROOT -> RootfileContent(
                            isDesktop = true,
                            initialSubPath = win.rootSubPath,
                            onOpenCode = { path -> onOpenWindow(AppKind.CODE, path, null) }
                        )
                        AppKind.CODE -> CodehubContent(
                            isDesktop = true,
                            initialPath = win.codePath
                        )
                        AppKind.TERM -> TerminalContent(
                            isDesktop = true,
                            onClose = { onCloseWindow(AppKind.TERM) }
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

        // Slim Material 3 Top Shelf Bar (hides automatically in compact landscape when keyboard opens)
        AnimatedVisibility(
            visible = !hideChromeForIme,
            enter = slideInVertically(initialOffsetY = { -it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)),
            exit = slideOutVertically(targetOffsetY = { -it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 120), easing = KMotion.EmphasizedAccel)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarH.dp)
                    .background(cs.surfaceContainerLow.copy(alpha = 0.94f))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Kith Brand Menu
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (kithMenuOpen) cs.surfaceContainerHighest else Color.Transparent)
                        .clickable {
                            kithMenuOpen = !kithMenuOpen
                            windowMenuOpen = false
                            controlCenterOpen = false
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    KithLogoMark(size = 16.dp)
                    Text(
                        focusedKind?.title ?: "Kith",
                        color = cs.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Workspace segmented pill (1 · 2 · 3)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceContainerHigh)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (0..2).forEach { sIdx ->
                        val isCurrent = sIdx == activeSpace
                        val hasWins = windows.any { it.space == sIdx }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isCurrent) cs.primaryContainer else Color.Transparent)
                                .clickable { onSelectSpace(sIdx); dismissPopovers() }
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    "${sIdx + 1}",
                                    color = if (isCurrent) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                                )
                                if (hasWins && !isCurrent) {
                                    Box(Modifier.size(4.dp).clip(CircleShape).background(cs.primary.copy(alpha = 0.75f)))
                                }
                            }
                        }
                    }
                }

                if (focusedKind != null) {
                    Spacer(Modifier.width(8.dp))
                    TopShelfAction("Window") {
                        windowMenuOpen = !windowMenuOpen
                        kithMenuOpen = false
                        controlCenterOpen = false
                    }
                }

                Spacer(Modifier.weight(1f))

                // Search Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(cs.surfaceContainerHigh)
                        .clickable { dismissPopovers(); onOpenSpotlight() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    KGlyph(KIcon.SEARCH, color = cs.onSurfaceVariant, size = 13.dp)
                    if (!useLeftRail || screenW > 680f) {
                        Text("Search", color = cs.onSurfaceVariant, fontSize = 11.5.sp)
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Quick Settings Icon
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (controlCenterOpen) cs.primaryContainer else Color.Transparent)
                        .clickable {
                            controlCenterOpen = !controlCenterOpen
                            kithMenuOpen = false
                            windowMenuOpen = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    KGlyph(
                        KIcon.SLIDERS,
                        color = if (controlCenterOpen) cs.onPrimaryContainer else cs.onSurface,
                        size = 15.dp
                    )
                }

                if (!useLeftRail) {
                    Spacer(Modifier.width(8.dp))
                    BatteryPill(battery)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                        color = cs.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = cs.outlineVariant,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Compact Landscape: Left Material 3 Navigation Rail (NO bottom dock stealing height!)
        AnimatedVisibility(
            visible = useLeftRail && !imeVisible,
            enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)),
            exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 120), easing = KMotion.EmphasizedAccel)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(top = topBarH.dp)
        ) {
            Row(modifier = Modifier.fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .width(58.dp)
                        .fillMaxHeight()
                        .background(cs.surfaceContainerLow.copy(alpha = 0.94f))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    M3RailItem(
                        icon = KIcon.HOME,
                        label = "Home",
                        selected = focusedKind == null && !launchpadOpen,
                        hasDot = false,
                        onClick = {
                            dismissPopovers()
                            onToggleLaunchpad(false)
                            onMinimizeAll()
                        }
                    )
                    M3RailItem(
                        icon = KIcon.FOLDER,
                        label = "Files",
                        selected = focusedKind == AppKind.ROOT && !launchpadOpen,
                        hasDot = spaceWindows.any { it.kind == AppKind.ROOT },
                        onClick = { dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.ROOT, null, null) }
                    )
                    M3RailItem(
                        icon = KIcon.CODE,
                        label = "Code",
                        selected = focusedKind == AppKind.CODE && !launchpadOpen,
                        hasDot = spaceWindows.any { it.kind == AppKind.CODE },
                        onClick = { dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.CODE, null, null) }
                    )
                    M3RailItem(
                        icon = KIcon.TERMINAL,
                        label = "Shell",
                        selected = focusedKind == AppKind.TERM && !launchpadOpen,
                        hasDot = spaceWindows.any { it.kind == AppKind.TERM },
                        onClick = { dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.TERM, null, null) }
                    )

                    Spacer(Modifier.weight(1f))

                    M3RailItem(
                        icon = KIcon.SLIDERS,
                        label = "Prefs",
                        selected = focusedKind == AppKind.SETTINGS && !launchpadOpen,
                        hasDot = spaceWindows.any { it.kind == AppKind.SETTINGS },
                        onClick = { dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.SETTINGS, null, null) }
                    )
                    M3RailItem(
                        icon = KIcon.GRID,
                        label = "Apps",
                        selected = launchpadOpen,
                        hasDot = false,
                        onClick = { dismissPopovers(); onToggleLaunchpad(!launchpadOpen) }
                    )
                }
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(cs.outlineVariant))
            }
        }

        // Tablet Landscape: Grounded Material 3 Bottom Shelf (clean ChromeOS-style, never floats over apps!)
        AnimatedVisibility(
            visible = !useLeftRail && !imeVisible,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(KMotion.intDuration(reduceMotion, 120), easing = KMotion.EmphasizedAccel)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(cs.surfaceContainerLow.copy(alpha = 0.96f))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    M3ShelfIcon(KIcon.HOME, "Desktop", focusedKind == null && !launchpadOpen, false) {
                        dismissPopovers(); onToggleLaunchpad(false); onMinimizeAll()
                    }
                    M3ShelfIcon(KIcon.GRID, "Apps", launchpadOpen, false) {
                        dismissPopovers(); onToggleLaunchpad(!launchpadOpen)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.width(1.dp).height(26.dp).background(cs.outlineVariant))
                    Spacer(Modifier.width(12.dp))
                    M3ShelfIcon(KIcon.FOLDER, "Files", focusedKind == AppKind.ROOT, spaceWindows.any { it.kind == AppKind.ROOT }) {
                        dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.ROOT, null, null)
                    }
                    M3ShelfIcon(KIcon.CODE, "Codehub", focusedKind == AppKind.CODE, spaceWindows.any { it.kind == AppKind.CODE }) {
                        dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.CODE, null, null)
                    }
                    M3ShelfIcon(KIcon.TERMINAL, "Terminal", focusedKind == AppKind.TERM, spaceWindows.any { it.kind == AppKind.TERM }) {
                        dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.TERM, null, null)
                    }
                    M3ShelfIcon(KIcon.SLIDERS, "Settings", focusedKind == AppKind.SETTINGS, spaceWindows.any { it.kind == AppKind.SETTINGS }) {
                        dismissPopovers(); onToggleLaunchpad(false); onOpenWindow(AppKind.SETTINGS, null, null)
                    }

                    val pinnedApps = pins.mapNotNull { pkg -> apps.find { it.pkg == pkg } }
                    if (pinnedApps.isNotEmpty()) {
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.width(1.dp).height(26.dp).background(cs.outlineVariant))
                        Spacer(Modifier.width(12.dp))
                        pinnedApps.forEach { app ->
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .springClickable(haptic = true) {
                                        ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { ctx.startActivity(it) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(app.icon, contentDescription = app.label, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                    }

                    if (minimizedInSpace.isNotEmpty()) {
                        Spacer(Modifier.width(10.dp))
                        minimizedInSpace.forEach { mw ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cs.surfaceContainerHigh)
                                    .clickable { onOpenWindow(mw.kind, null, null) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                BuiltInIcon(mw.kind, 18.dp)
                                Text(mw.kind.title, color = cs.onSurface, fontSize = 11.5.sp)
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                }
            }
        }

        // Kith Menu Dropdown (anchored top-left to Kith button)
        AnimatedVisibility(
            visible = kithMenuOpen,
            enter = fadeIn(tween(110)) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(0f, 0f),
                animationSpec = KMotion.springSnappy(reduceMotion)
            ),
            exit = fadeOut(tween(90)) + scaleOut(
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(0f, 0f),
                animationSpec = tween(90)
            ),
            modifier = Modifier.align(Alignment.TopStart).padding(top = (topBarH + 4f).dp, start = 10.dp)
        ) {
            M3DropdownCard(width = 216.dp) {
                MenuItemRow("About Kith") { onOpenWindow(AppKind.ABOUT, null, null); kithMenuOpen = false }
                MenuItemRow("Settings") { onOpenWindow(AppKind.SETTINGS, null, null); kithMenuOpen = false }
                MenuDivider()
                MenuItemRow("Open Files") { onOpenWindow(AppKind.ROOT, null, null); kithMenuOpen = false }
                MenuItemRow("Open Codehub") { onOpenWindow(AppKind.CODE, null, null); kithMenuOpen = false }
                MenuItemRow("Open Terminal") { onOpenWindow(AppKind.TERM, null, null); kithMenuOpen = false }
                MenuDivider()
                MenuItemRow("Switch to Phone Mode") { onLayoutMode(LayoutMode.MOBILE); kithMenuOpen = false }
                if (windows.isNotEmpty()) {
                    MenuItemRow("Close All Windows") { onCloseAllWindows(); kithMenuOpen = false }
                }
            }
        }

        // Window Management Dropdown (anchored top-left to Window trigger)
        AnimatedVisibility(
            visible = windowMenuOpen,
            enter = fadeIn(tween(110)) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(0.25f, 0f),
                animationSpec = KMotion.springSnappy(reduceMotion)
            ),
            exit = fadeOut(tween(90)) + scaleOut(
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(0.25f, 0f),
                animationSpec = tween(90)
            ),
            modifier = Modifier.align(Alignment.TopStart).padding(top = (topBarH + 4f).dp, start = 156.dp)
        ) {
            M3DropdownCard(width = 200.dp) {
                val target = focusedKind
                MenuItemRow("Split Left", enabled = target != null) {
                    if (target != null) onSnapWindow(target, "left", contentW, usableH)
                    windowMenuOpen = false
                }
                MenuItemRow("Split Right", enabled = target != null) {
                    if (target != null) onSnapWindow(target, "right", contentW, usableH)
                    windowMenuOpen = false
                }
                MenuItemRow("Center Window", enabled = target != null) {
                    if (target != null) onSnapWindow(target, "center", contentW, usableH)
                    windowMenuOpen = false
                }
                MenuItemRow("Maximize / Restore", enabled = target != null) {
                    if (target != null) onToggleMaximize(target)
                    windowMenuOpen = false
                }
                MenuDivider()
                MenuItemRow("Cascade All", enabled = spaceWindows.isNotEmpty()) {
                    onCascadeWindows(contentW, usableH)
                    windowMenuOpen = false
                }
                MenuItemRow("Show Desktop", enabled = spaceWindows.any { !it.minimized }) {
                    onMinimizeAll()
                    windowMenuOpen = false
                }
            }
        }

        // Quick Settings Popover (anchored top-right to sliders trigger)
        AnimatedVisibility(
            visible = controlCenterOpen,
            enter = fadeIn(tween(130)) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = KMotion.springSnappy(reduceMotion)
            ),
            exit = fadeOut(tween(90)) + scaleOut(
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = tween(90)
            ),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = (topBarH + 4f).dp, end = 10.dp)
        ) {
            ControlCenterPopover(
                wallpaperConfig = wallpaperConfig,
                accent = accent,
                layoutMode = layoutMode,
                reduceMotion = reduceMotion,
                battery = battery,
                onWallpaperConfig = onWallpaperConfig,
                onAccent = onAccent,
                onLayoutMode = onLayoutMode,
                onReduceMotion = onReduceMotion,
                onOpenSettings = { onOpenWindow(AppKind.SETTINGS, null, null); controlCenterOpen = false }
            )
        }

        // Fullscreen App Launcher Sheet
        DesktopLaunchpad(
            visible = launchpadOpen,
            apps = apps,
            pins = pins,
            reduceMotion = reduceMotion,
            onPin = onTogglePin,
            onClose = { onToggleLaunchpad(false) }
        )
    }
}

@Composable
private fun M3RailItem(
    icon: KIcon,
    label: String,
    selected: Boolean,
    hasDot: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) cs.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            KGlyph(
                icon,
                color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                size = 18.dp
            )
            if (hasDot && !selected) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 2.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(cs.primary)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun M3ShelfIcon(
    icon: KIcon,
    label: String,
    selected: Boolean,
    isOpen: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = label }
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (selected) cs.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            KGlyph(
                icon,
                color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                size = 19.dp
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier
                .width(if (selected) 16.dp else if (isOpen) 6.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (selected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.6f))
        )
    }
}

@Composable
private fun M3DropdownCard(width: androidx.compose.ui.unit.Dp, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.width(width),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

@Composable
private fun DesktopClockWidget(
    now: Date,
    battery: BatteryStatus,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val sto = remember(now) { readStorage() }
    val mem = remember(now) { readMemory(ctx) }
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.width(if (compact) 210.dp else 256.dp),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
    ) {
        Column(Modifier.padding(if (compact) 16.dp else 22.dp)) {
            Text(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                color = cs.onSurface,
                fontSize = if (compact) 38.sp else 48.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.5).sp
            )
            Text(
                SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now),
                color = cs.onSurfaceVariant,
                fontSize = if (compact) 12.sp else 13.5.sp
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatPill("BAT", "${battery.pct}%", if (battery.pct < 20) K.red else K.green, Modifier.weight(1f))
                MiniStatPill("RAM", "${(mem.fraction * 100).roundToInt()}%", cs.primary, Modifier.weight(1f))
                MiniStatPill("DISK", "${(sto.fraction * 100).roundToInt()}%", K.arch, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${deviceSummary()} · up ${formatUptime()}",
                color = K.dim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DesktopLauncherTile(
    title: String,
    subtitle: String,
    icon: KIcon,
    tint: Color,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .width(156.dp)
            .springClickable(scaleDown = 0.96f, haptic = true, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLow.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                KGlyph(icon, color = tint, size = 18.dp)
            }
            Column {
                Text(title, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(subtitle, color = cs.onSurfaceVariant, fontSize = 10.5.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cs.surfaceContainerHighest.copy(alpha = 0.7f))
            .padding(horizontal = 7.dp, vertical = 5.dp)
    ) {
        Text(label, color = cs.onSurfaceVariant, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
        Text(value, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun TopShelfAction(label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = cs.onSurfaceVariant, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MenuItemRow(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(label, color = if (enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 12.5.sp)
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun BatteryPill(battery: BatteryStatus) {
    val cs = MaterialTheme.colorScheme
    val fill = when {
        battery.charging -> K.green
        battery.pct <= 20 -> cs.error
        else -> cs.onSurface
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("${battery.pct}%", color = cs.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .border(1.dp, cs.onSurfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                    .padding(1.5.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((battery.pct / 100f).coerceIn(0.08f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(fill)
                )
            }
            Box(
                Modifier
                    .padding(start = 1.dp)
                    .width(1.5.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(cs.onSurfaceVariant.copy(alpha = 0.65f))
            )
        }
    }
}

@Composable
private fun ControlCenterPopover(
    wallpaperConfig: WallpaperConfig,
    accent: AccentPreset,
    layoutMode: LayoutMode,
    reduceMotion: Boolean,
    battery: BatteryStatus,
    onWallpaperConfig: (WallpaperConfig) -> Unit,
    onAccent: (AccentPreset) -> Unit,
    onLayoutMode: (LayoutMode) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val mem = remember { readMemory(ctx) }
    Surface(
        modifier = Modifier.width(284.dp),
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 14.dp,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, cs.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("WALLPAPER", color = K.muted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    WallpaperPreset.entries.forEach { preset ->
                        val active = !wallpaperConfig.useCustom && preset == wallpaperConfig.preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(preset.orbA, preset.orbB)))
                                .border(if (active) 2.dp else 1.dp, if (active) Color.White else cs.outlineVariant, RoundedCornerShape(8.dp))
                                .springClickable { onWallpaperConfig(wallpaperConfig.copy(preset = preset, useCustom = false)) }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                AccentPreset.entries.forEach { a ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(a.primary)
                            .border(if (a == accent) 2.dp else 0.dp, Color.White, CircleShape)
                            .springClickable { onAccent(a) }
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("Theme", color = K.muted, fontSize = 10.5.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LayoutMode.entries.forEach { mode ->
                    val active = mode == layoutMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) cs.primaryContainer else cs.surfaceContainerHighest)
                            .springClickable { onLayoutMode(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            mode.label,
                            color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (reduceMotion) cs.primaryContainer else cs.surfaceContainerHighest)
                        .springClickable { onReduceMotion(!reduceMotion) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (reduceMotion) "Motion: Low" else "Motion: Full",
                        color = if (reduceMotion) cs.onPrimaryContainer else cs.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.surfaceContainerHighest)
                        .springClickable(onClick = onOpenSettings)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("All Settings", color = cs.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.surfaceContainerHighest.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("RAM ${(mem.fraction * 100).roundToInt()}%", color = cs.onSurfaceVariant, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                Text("BAT ${battery.pct}%", color = cs.onSurfaceVariant, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                Text("UP ${formatUptime()}", color = cs.onSurfaceVariant, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun M3DesktopWindow(
    state: DesktopWindowState,
    isFocused: Boolean,
    contentW: Float,
    usableH: Float,
    compactIme: Boolean,
    reduceMotion: Boolean,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    onSnapPreview: (SnapZone) -> Unit,
    onSnapCommit: (SnapZone) -> Unit,
    onBoundsChange: (Float, Float, Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    val latestState by rememberUpdatedState(state)
    var currentSnapZone by remember { mutableStateOf(SnapZone.NONE) }
    var isDragging by remember { mutableStateOf(false) }
    var isResizing by remember { mutableStateOf(false) }

    val targetX = if (state.maximized || compactIme) 0f else state.xDp
    val targetY = if (state.maximized || compactIme) 0f else state.yDp
    val targetW = if (state.maximized || compactIme) contentW else state.wDp.coerceAtMost(contentW)
    val targetH = if (state.maximized || compactIme) usableH else state.hDp.coerceAtMost(usableH)

    val alpha by animateFloatAsState(
        targetValue = if (state.minimized) 0f else 1f,
        animationSpec = tween(KMotion.intDuration(reduceMotion, 160), easing = KMotion.Standard),
        label = "win_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (state.minimized) 0.90f else 1f,
        animationSpec = KMotion.springWindow(reduceMotion),
        label = "win_scale"
    )
    if (alpha <= 0.01f && state.minimized) return

    // True 1:1 direct manipulation during active drag/resize; spring settle only on release/snap/maximize
    val animX by animateDpAsState(targetX.dp, KMotion.dpSpring(reduceMotion), label = "wx")
    val animY by animateDpAsState(targetY.dp, KMotion.dpSpring(reduceMotion), label = "wy")
    val animW by animateDpAsState(targetW.dp, KMotion.dpSpring(reduceMotion), label = "ww")
    val animH by animateDpAsState(targetH.dp, KMotion.dpSpring(reduceMotion), label = "wh")
    val ax = if (isDragging) targetX.dp else animX
    val ay = if (isDragging) targetY.dp else animY
    val aw = if (isResizing) targetW.dp else animW
    val ah = if (isResizing) targetH.dp else animH
    val winRadius = if (state.maximized || compactIme) 0.dp else 16.dp

    Column(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = with(density) { ax.roundToPx() },
                    y = with(density) { ay.roundToPx() }
                )
            }
            .width(aw)
            .height(ah)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (state.maximized || compactIme) Modifier
                else Modifier.shadow(
                    elevation = if (isFocused) 18.dp else 8.dp,
                    shape = RoundedCornerShape(winRadius),
                    ambientColor = Color.Black,
                    spotColor = Color.Black
                )
            )
            .clip(RoundedCornerShape(winRadius))
            .background(cs.surface)
            .then(
                if (state.maximized || compactIme) Modifier
                else Modifier.border(
                    width = 0.8.dp,
                    color = if (isFocused) cs.outline else cs.outlineVariant,
                    shape = RoundedCornerShape(winRadius)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFocus
            )
    ) {
        // Slim Material 3 Window Header (auto-hides in compact landscape when keyboard is open so content has 100% height!)
        if (!compactIme) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(if (isFocused) cs.surfaceContainer else cs.surfaceContainerLow)
                    .pointerInput(state.kind, state.maximized, contentW, usableH) {
                        detectDragGestures(
                            onDragStart = {
                                isDragging = true
                                onFocus()
                            },
                            onDragEnd = {
                                isDragging = false
                                if (currentSnapZone != SnapZone.NONE) {
                                    onSnapCommit(currentSnapZone)
                                    currentSnapZone = SnapZone.NONE
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                currentSnapZone = SnapZone.NONE
                                onSnapPreview(SnapZone.NONE)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val cur = latestState
                                if (!cur.maximized) {
                                    val dx = dragAmount.x / density.density
                                    val dy = dragAmount.y / density.density
                                    val nx = (cur.xDp + dx).coerceIn(-(cur.wDp - 140f), (contentW - 140f).coerceAtLeast(0f))
                                    val ny = (cur.yDp + dy).coerceIn(0f, (usableH - 56f).coerceAtLeast(0f))
                                    onBoundsChange(nx, ny, cur.wDp, cur.hDp)

                                    val zone = when {
                                        nx <= 10f -> SnapZone.LEFT
                                        nx + cur.wDp >= contentW - 10f -> SnapZone.RIGHT
                                        ny <= 2f && cur.yDp <= 4f -> SnapZone.TOP_MAX
                                        else -> SnapZone.NONE
                                    }
                                    if (zone != currentSnapZone) {
                                        currentSnapZone = zone
                                        onSnapPreview(zone)
                                    }
                                }
                            }
                        )
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BuiltInIcon(state.kind, 18.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    state.title,
                    color = if (isFocused) cs.onSurface else cs.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                WindowCaptionButton("−", "Minimize", onClick = onMinimize)
                WindowCaptionButton(if (state.maximized) "❐" else "□", "Maximize", onClick = onMaximize)
                WindowCaptionButton("×", "Close", danger = true, onClick = onClose)
            }
            HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            content()
            if (!state.maximized && !compactIme) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .pointerInput(state.kind, contentW, usableH) {
                            detectDragGestures(
                                onDragStart = {
                                    isResizing = true
                                    onFocus()
                                },
                                onDragEnd = { isResizing = false },
                                onDragCancel = { isResizing = false },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val cur = latestState
                                    val dx = dragAmount.x / density.density
                                    val dy = dragAmount.y / density.density
                                    onBoundsChange(
                                        cur.xDp,
                                        cur.yDp,
                                        (cur.wDp + dx).coerceIn(300f, contentW),
                                        (cur.hDp + dy).coerceIn(180f, usableH)
                                    )
                                }
                            )
                        }
                ) {
                    val c = cs.onSurfaceVariant.copy(alpha = if (isFocused) 0.45f else 0.2f)
                    val sw = 1.6f
                    drawLine(c, Offset(size.width * 0.42f, size.height * 0.88f), Offset(size.width * 0.88f, size.height * 0.42f), sw, StrokeCap.Round)
                    drawLine(c, Offset(size.width * 0.66f, size.height * 0.88f), Offset(size.width * 0.88f, size.height * 0.66f), sw, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun WindowCaptionButton(
    glyph: String,
    desc: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = desc }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            glyph,
            color = if (danger) cs.error else cs.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopLaunchpad(
    visible: Boolean,
    apps: List<AppEntry>,
    pins: List<String>,
    reduceMotion: Boolean,
    onPin: (String) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(KMotion.intDuration(reduceMotion, 180), easing = KMotion.EmphasizedDecel)) +
            scaleIn(initialScale = 1.02f, animationSpec = KMotion.springWindow(reduceMotion)),
        exit = fadeOut(tween(KMotion.intDuration(reduceMotion, 130), easing = KMotion.EmphasizedAccel))
    ) {
        var q by remember { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(cs.background.copy(alpha = 0.94f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(cs.surfaceContainerHigh)
                    .border(0.5.dp, cs.outlineVariant, RoundedCornerShape(21.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KGlyph(KIcon.SEARCH, color = cs.onSurfaceVariant, size = 16.dp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (q.isEmpty()) Text("Search apps…", color = K.dim, fontSize = 13.5.sp)
                    BasicTextField(
                        value = q,
                        onValueChange = { q = it },
                        singleLine = true,
                        textStyle = TextStyle(color = cs.onSurface, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(cs.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (q.isNotEmpty()) {
                    KGlyph(KIcon.CLOSE, color = K.dim, size = 16.dp, modifier = Modifier.clickable { q = "" })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Long-press any app to pin to tablet shelf (max 4)", color = K.muted, fontSize = 11.sp)
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).widthIn(max = 980.dp).fillMaxWidth()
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
                            .padding(8.dp)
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
        }
    }
}
