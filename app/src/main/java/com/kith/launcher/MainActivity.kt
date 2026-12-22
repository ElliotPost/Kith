package com.kith.launcher

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent { KithRoot() }
    }
}

@Composable
fun KithRoot() {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val isHome = remember(tick) { isDefaultHome(ctx) }
    var setupDone by remember { mutableStateOf(KithPrefs.loadSetupDone(ctx)) }
    var wallpaperConfig by remember { mutableStateOf(KithPrefs.loadWallpaperConfig(ctx)) }
    var accent by remember { mutableStateOf(KithPrefs.loadAccent(ctx)) }
    var layoutMode by remember { mutableStateOf(KithPrefs.loadLayoutMode(ctx)) }
    var reduceMotion by remember { mutableStateOf(KithPrefs.loadReduceMotion(ctx)) }
    var showDesktopWidget by remember { mutableStateOf(KithPrefs.loadDesktopWidget(ctx)) }
    var activeSpace by remember { mutableIntStateOf(KithPrefs.loadActiveSpace(ctx)) }
    var pins by remember { mutableStateOf(KithPrefs.loadPins(ctx)) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    var spotlightOpen by remember { mutableStateOf(false) }
    var launchpadOpen by remember { mutableStateOf(false) }
    var mobileDrawerOpen by remember { mutableStateOf(false) }
    var mobileActiveApp by remember { mutableStateOf<AppKind?>(null) }
    var mobileCodePath by remember { mutableStateOf<String?>(null) }
    var desktopWindows by remember { mutableStateOf(KithPrefs.loadWindows(ctx)) }

    // Persist workspace window state cleanly whenever it changes
    LaunchedEffect(desktopWindows) {
        KithPrefs.saveWindows(ctx, desktopWindows)
    }

    LaunchedEffect(tick) {
        apps = withContext(Dispatchers.Default) { loadApps(ctx) }
    }

    fun updateWallpaperConfig(cfg: WallpaperConfig) {
        wallpaperConfig = cfg
        KithPrefs.saveWallpaperConfig(ctx, cfg)
    }

    fun updateAccent(a: AccentPreset) {
        accent = a
        KithPrefs.saveAccent(ctx, a)
    }

    fun updateLayoutMode(m: LayoutMode) {
        layoutMode = m
        KithPrefs.saveLayoutMode(ctx, m)
    }

    fun updateReduceMotion(v: Boolean) {
        reduceMotion = v
        KithPrefs.saveReduceMotion(ctx, v)
    }

    fun updateDesktopWidget(v: Boolean) {
        showDesktopWidget = v
        KithPrefs.saveDesktopWidget(ctx, v)
    }

    fun updateActiveSpace(space: Int) {
        activeSpace = space.coerceIn(0, 2)
        KithPrefs.saveActiveSpace(ctx, activeSpace)
    }

    fun openDesktopWindow(kind: AppKind, codePath: String?, rootSubPath: String?, screenW: Float, screenH: Float) {
        val existing = desktopWindows.find { it.kind == kind }
        if (existing != null) {
            // Switch to its space if it's already open there, or pull forward and unminimize
            if (existing.space != activeSpace) updateActiveSpace(existing.space)
            val updated = existing.copy(
                minimized = false,
                codePath = codePath ?: existing.codePath,
                rootSubPath = rootSubPath ?: existing.rootSubPath
            )
            desktopWindows = desktopWindows.filterNot { it.kind == kind } + updated
            return
        }
        val inSpace = desktopWindows.count { it.space == activeSpace }
        val offset = (inSpace % 5) * 24f
        val defaultMax = screenH < 500f
        val (w, h) = when (kind) {
            AppKind.ABOUT -> 420f to 340f
            AppKind.SETTINGS -> 540f to 420f
            else -> (screenW * 0.78f).coerceIn(480f, 900f) to ((screenH - 80f) * 0.88f).coerceIn(240f, 620f)
        }
        val cw = w.coerceAtMost((screenW - 20f).coerceAtLeast(320f))
        val ch = h.coerceAtMost((screenH - 88f).coerceAtLeast(190f))
        val x = ((screenW - cw) / 2f + offset - 20f).coerceIn(8f, (screenW - cw - 8f).coerceAtLeast(8f))
        val y = (8f + offset).coerceIn(4f, (screenH - 96f - ch).coerceAtLeast(4f))
        desktopWindows = desktopWindows + DesktopWindowState(
            kind = kind,
            title = kind.title,
            xDp = x,
            yDp = y,
            wDp = cw,
            hDp = ch,
            maximized = defaultMax,
            space = activeSpace,
            codePath = codePath,
            rootSubPath = rootSubPath
        )
    }

    fun snapWindow(kind: AppKind, zone: String, screenW: Float, usableH: Float) {
        desktopWindows = desktopWindows.map { w ->
            if (w.kind != kind) w
            else when (zone) {
                "left" -> w.copy(xDp = 6f, yDp = 4f, wDp = (screenW / 2f - 9f).coerceAtLeast(300f), hDp = (usableH - 6f).coerceAtLeast(190f), maximized = false, minimized = false)
                "right" -> w.copy(xDp = (screenW / 2f + 3f), yDp = 4f, wDp = (screenW / 2f - 9f).coerceAtLeast(300f), hDp = (usableH - 6f).coerceAtLeast(190f), maximized = false, minimized = false)
                "center" -> {
                    val nw = (screenW * 0.70f).coerceIn(360f, 860f).coerceAtMost(screenW - 20f)
                    val nh = (usableH * 0.84f).coerceIn(220f, 600f).coerceAtMost(usableH - 12f)
                    w.copy(xDp = (screenW - nw) / 2f, yDp = (usableH - nh) / 2f, wDp = nw, hDp = nh, maximized = false, minimized = false)
                }
                else -> w
            }
        }
    }

    fun cascadeWindows(screenW: Float, usableH: Float) {
        var idx = 0
        val nw = (screenW * 0.68f).coerceIn(360f, 760f).coerceAtMost(screenW - 40f)
        val nh = (usableH * 0.76f).coerceIn(220f, 520f).coerceAtMost(usableH - 36f)
        desktopWindows = desktopWindows.map { w ->
            if (w.space != activeSpace) w
            else {
                val off = (idx++ % 5) * 24f
                w.copy(
                    xDp = (18f + off).coerceAtMost((screenW - nw - 8f).coerceAtLeast(8f)),
                    yDp = (10f + off).coerceAtMost((usableH - nh - 8f).coerceAtLeast(8f)),
                    wDp = nw,
                    hDp = nh,
                    maximized = false,
                    minimized = false
                )
            }
        }
    }

    MaterialTheme(
        colorScheme = kithDarkColorScheme(accent),
        typography = KithTypography,
        shapes = KithShapes
    ) {
    CompositionLocalProvider(LocalKithAccent provides accent) {
        if (!isHome && !setupDone) {
            SetupScreen(
                wallpaperConfig = wallpaperConfig,
                reduceMotion = reduceMotion,
                onDone = {
                    setupDone = true
                    KithPrefs.saveSetupDone(ctx, true)
                }
            )
            return@CompositionLocalProvider
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenW = maxWidth.value
            val screenH = maxHeight.value
            val isDesktop = when (layoutMode) {
                LayoutMode.AUTO -> maxWidth > maxHeight && maxWidth.value >= 560f
                LayoutMode.DESKTOP -> true
                LayoutMode.MOBILE -> false
            }

            BackHandler(
                enabled = spotlightOpen || launchpadOpen || mobileDrawerOpen || mobileActiveApp != null ||
                    desktopWindows.any { it.space == activeSpace && !it.minimized }
            ) {
                when {
                    spotlightOpen -> spotlightOpen = false
                    launchpadOpen -> launchpadOpen = false
                    mobileDrawerOpen -> mobileDrawerOpen = false
                    isDesktop -> {
                        val top = desktopWindows.lastOrNull { it.space == activeSpace && !it.minimized }
                        if (top != null) desktopWindows = desktopWindows.filterNot { it.kind == top.kind }
                    }
                    mobileActiveApp != null -> {
                        mobileActiveApp = null
                        mobileCodePath = null
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                KithWallpaper(config = wallpaperConfig, reduceMotion = reduceMotion)

                Crossfade(
                    targetState = isDesktop,
                    animationSpec = tween(KMotion.intDuration(reduceMotion, 260)),
                    label = "shell_mode"
                ) { desktop ->
                    if (desktop) {
                        DesktopShell(
                            apps = apps,
                            pins = pins,
                            wallpaperConfig = wallpaperConfig,
                            accent = accent,
                            layoutMode = layoutMode,
                            reduceMotion = reduceMotion,
                            showDesktopWidget = showDesktopWidget,
                            activeSpace = activeSpace,
                            windows = desktopWindows,
                            launchpadOpen = launchpadOpen,
                            onSelectSpace = ::updateActiveSpace,
                            onTogglePin = { pins = KithPrefs.togglePin(ctx, pins, it) },
                            onOpenWindow = { kind, codePath, rootSub ->
                                openDesktopWindow(kind, codePath, rootSub, screenW, screenH)
                            },
                            onFocusWindow = { kind ->
                                val w = desktopWindows.find { it.kind == kind }
                                if (w != null) desktopWindows = desktopWindows.filterNot { it.kind == kind } + w
                            },
                            onCloseWindow = { kind -> desktopWindows = desktopWindows.filterNot { it.kind == kind } },
                            onToggleMinimize = { kind ->
                                desktopWindows = desktopWindows.map {
                                    if (it.kind == kind) it.copy(minimized = !it.minimized) else it
                                }
                            },
                            onToggleMaximize = { kind ->
                                desktopWindows = desktopWindows.map {
                                    if (it.kind == kind) it.copy(maximized = !it.maximized, minimized = false) else it
                                }
                            },
                            onSnapWindow = ::snapWindow,
                            onUpdateBounds = { kind, nx, ny, nw, nh ->
                                desktopWindows = desktopWindows.map {
                                    if (it.kind == kind) it.copy(xDp = nx, yDp = ny, wDp = nw, hDp = nh) else it
                                }
                            },
                            onCascadeWindows = ::cascadeWindows,
                            onMinimizeAll = {
                                desktopWindows = desktopWindows.map {
                                    if (it.space == activeSpace) it.copy(minimized = true) else it
                                }
                            },
                            onCloseAllWindows = {
                                desktopWindows = desktopWindows.filterNot { it.space == activeSpace }
                            },
                            onToggleLaunchpad = { launchpadOpen = it },
                            onOpenSpotlight = { spotlightOpen = true },
                            onWallpaperConfig = ::updateWallpaperConfig,
                            onAccent = ::updateAccent,
                            onLayoutMode = ::updateLayoutMode,
                            onReduceMotion = ::updateReduceMotion,
                            onDesktopWidget = ::updateDesktopWidget
                        )
                    } else {
                        MobileShell(
                            apps = apps,
                            pins = pins,
                            wallpaperConfig = wallpaperConfig,
                            accent = accent,
                            layoutMode = layoutMode,
                            reduceMotion = reduceMotion,
                            showDesktopWidget = showDesktopWidget,
                            activeApp = mobileActiveApp,
                            activeCodePath = mobileCodePath,
                            drawerOpen = mobileDrawerOpen,
                            onTogglePin = { pins = KithPrefs.togglePin(ctx, pins, it) },
                            onOpenApp = { kind, path ->
                                mobileCodePath = path
                                mobileActiveApp = kind
                            },
                            onCloseApp = {
                                mobileActiveApp = null
                                mobileCodePath = null
                            },
                            onToggleDrawer = { mobileDrawerOpen = it },
                            onOpenSpotlight = { spotlightOpen = true },
                            onWallpaperConfig = ::updateWallpaperConfig,
                            onAccent = ::updateAccent,
                            onLayoutMode = ::updateLayoutMode,
                            onReduceMotion = ::updateReduceMotion,
                            onDesktopWidget = ::updateDesktopWidget
                        )
                    }
                }

                SpotlightOverlay(
                    visible = spotlightOpen,
                    apps = apps,
                    reduceMotion = reduceMotion,
                    onOpenBuiltIn = { kind ->
                        if (isDesktop) openDesktopWindow(kind, null, null, screenW, screenH)
                        else mobileActiveApp = kind
                    },
                    onChangeWallpaper = {
                        val vals = WallpaperPreset.entries
                        updateWallpaperConfig(
                            wallpaperConfig.copy(
                                preset = vals[(vals.indexOf(wallpaperConfig.preset) + 1) % vals.size],
                                useCustom = false
                            )
                        )
                    },
                    onCycleLayout = {
                        val vals = LayoutMode.entries
                        updateLayoutMode(vals[(vals.indexOf(layoutMode) + 1) % vals.size])
                    },
                    onDismiss = { spotlightOpen = false }
                )
            }
        }
    }
    }
}
