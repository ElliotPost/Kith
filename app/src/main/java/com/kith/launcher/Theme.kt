package com.kith.launcher

import android.content.Context
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Core Kith Material 3 tonal dark design tokens.
 * Clean, calm, high-contrast surfaces inspired by Google Pixel & ChromeOS M3.
 */
object K {
    // M3 dark tonal surface hierarchy
    val bg = Color(0xFF0A0D12)
    val bgDeep = Color(0xFF06080C)
    val surface = Color(0xFF10141B)
    val surfaceElevated = Color(0xFF171C26)
    val surfaceSoft = Color(0xFF1F2633)
    val editorBg = Color(0xFF0D1117)
    val editorPanel = Color(0xFF141923)
    val termBg = Color(0xFF090C11)

    // Restrained translucent chrome (only used on top/floating overlays, never under dense text)
    val glassDark = Color(0xF011161F)
    val glassMid = Color(0xE0161C27)
    val glassBar = Color(0xEB0E131B)
    val glassDock = Color(0xEB141A24)
    val glassCard = Color(0xD9131924)
    val glassBorder = Color(0x26FFFFFF)
    val glassBorderStrong = Color(0x3DFFFFFF)
    val glassBorderSubtle = Color(0x1AFFFFFF)

    // High-legibility WCAG AA+ typography colors
    val text = Color(0xFFE9EEF5)
    val textSecondary = Color(0xFFB3BECB)
    val dim = Color(0xFF8390A3)
    val muted = Color(0xFF5D687A)

    // Brand & semantic accents
    val amber = Color(0xFFFFB77C)
    val amberSoft = Color(0xFFFFDCC2)
    val amberDeep = Color(0xFFF28538)
    val orange = amber
    val arch = Color(0xFF7CC8FF)
    val blue = Color(0xFF8AB4F8)
    val green = Color(0xFF6DD58C)
    val red = Color(0xFFFF897D)
    val yellow = Color(0xFFFDD663)
    val lime = Color(0xFF6DD58C)
    val magenta = Color(0xFFD0BCFF)
    val teal = Color(0xFF5EEAD4)
    val rose = Color(0xFFFFB1C0)
    val frost = Color(0xFFD8E6F5)
}

enum class AccentPreset(
    val id: String,
    val label: String,
    val primary: Color,
    val soft: Color,
    val onPrimary: Color = Color(0xFF101318),
    val container: Color = Color(0xFF282D38)
) {
    AMBER("amber", "Amber", Color(0xFFFFB77C), Color(0xFFFFDCC2), Color(0xFF3E1F00), Color(0xFF4F2B0D)),
    SAPPHIRE("sapphire", "Sky", Color(0xFF8AB4F8), Color(0xFFC2E7FF), Color(0xFF002F65), Color(0xFF1B3A5C)),
    MINT("mint", "Mint", Color(0xFF5EEAD4), Color(0xFFCCFBF1), Color(0xFF003731), Color(0xFF10423D)),
    IRIS("iris", "Iris", Color(0xFFD0BCFF), Color(0xFFEADDFF), Color(0xFF381E72), Color(0xFF3D2E5E)),
    ROSE("rose", "Rose", Color(0xFFFFB1C0), Color(0xFFFFD9E1), Color(0xFF5E1128), Color(0xFF562534)),
    MONO("mono", "Silver", Color(0xFFDDE3EE), Color(0xFFF1F5F9), Color(0xFF1F242D), Color(0xFF2F3540));

    companion object {
        fun fromId(id: String?): AccentPreset = entries.find { it.id == id } ?: SAPPHIRE
    }
}

val LocalKithAccent = compositionLocalOf { AccentPreset.SAPPHIRE }

fun kithDarkColorScheme(accent: AccentPreset): ColorScheme = darkColorScheme(
    primary = accent.primary,
    onPrimary = accent.onPrimary,
    primaryContainer = accent.container,
    onPrimaryContainer = accent.soft,
    secondary = Color(0xFFBBC7DB),
    onSecondary = Color(0xFF253140),
    secondaryContainer = accent.container.copy(alpha = 0.85f),
    onSecondaryContainer = K.text,
    tertiary = K.teal,
    onTertiary = Color(0xFF003731),
    background = K.bg,
    onBackground = K.text,
    surface = K.surface,
    onSurface = K.text,
    surfaceVariant = K.surfaceElevated,
    onSurfaceVariant = K.textSecondary,
    surfaceContainerLowest = K.bgDeep,
    surfaceContainerLow = Color(0xFF12161E),
    surfaceContainer = K.surfaceElevated,
    surfaceContainerHigh = Color(0xFF1D2330),
    surfaceContainerHighest = Color(0xFF252C3B),
    outline = Color(0xFF424B5C),
    outlineVariant = Color(0xFF262E3C),
    error = K.red,
    onError = Color(0xFF410E0B)
)

val KithTypography = Typography(
    displayLarge = TextStyle(fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)
)

val KithShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun rememberImeVisible(): Boolean {
    val density = LocalDensity.current
    return WindowInsets.ime.getBottom(density) > 0
}

enum class WallpaperPreset(
    val id: String,
    val label: String,
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val orbA: Color,
    val orbB: Color,
    val orbC: Color,
    val showStars: Boolean = false
) {
    SEQUOIA_DUSK(
        id = "sequoia",
        label = "Sequoia",
        top = Color(0xFF0A1120),
        mid = Color(0xFF101B30),
        bottom = Color(0xFF070A11),
        orbA = Color(0xFF2563EB),
        orbB = Color(0xFFFF7A30),
        orbC = Color(0xFF0EA5E9),
        showStars = true
    ),
    KITSUNE_DAWN(
        id = "kitsune",
        label = "Kitsune",
        top = Color(0xFF160D15),
        mid = Color(0xFF211422),
        bottom = Color(0xFF0A080E),
        orbA = Color(0xFFFF7E36),
        orbB = Color(0xFFB45309),
        orbC = Color(0xFF7C3AED),
        showStars = false
    ),
    NORDIC_AURORA(
        id = "aurora",
        label = "Aurora",
        top = Color(0xFF051318),
        mid = Color(0xFF092128),
        bottom = Color(0xFF05090D),
        orbA = Color(0xFF14B8A6),
        orbB = Color(0xFF38BDF8),
        orbC = Color(0xFF4ADE80),
        showStars = true
    ),
    OBSIDIAN_PURE(
        id = "obsidian",
        label = "Obsidian",
        top = Color(0xFF090B0F),
        mid = Color(0xFF0F131A),
        bottom = Color(0xFF050608),
        orbA = Color(0xFF475569),
        orbB = Color(0xFF334155),
        orbC = Color(0xFF1E293B),
        showStars = false
    );

    companion object {
        fun fromId(id: String?): WallpaperPreset = entries.find { it.id == id } ?: SEQUOIA_DUSK
    }
}

enum class WallpaperScaleMode(val id: String, val label: String) {
    FILL("fill", "Fill"),
    FIT("fit", "Fit");

    companion object {
        fun fromId(id: String?): WallpaperScaleMode = entries.find { it.id == id } ?: FILL
    }
}

data class WallpaperConfig(
    val preset: WallpaperPreset = WallpaperPreset.SEQUOIA_DUSK,
    val useCustom: Boolean = false,
    val customPath: String? = null,
    val scaleMode: WallpaperScaleMode = WallpaperScaleMode.FILL,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val scrim: Float = 0.24f
)

enum class LayoutMode(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    DESKTOP("desktop", "Desktop"),
    MOBILE("mobile", "Phone");

    companion object {
        fun fromId(id: String?): LayoutMode = entries.find { it.id == id } ?: AUTO
    }
}

enum class AppKind(val id: String, val title: String) {
    ROOT("root", "Files"),
    CODE("code", "Codehub"),
    TERM("term", "Terminal"),
    SETTINGS("settings", "Settings"),
    ABOUT("about", "About Kith");

    companion object {
        fun fromId(id: String): AppKind? = entries.find { it.id == id }
    }
}

/**
 * Material 3 Emphasized Motion tokens honoring Reduce Motion.
 * Crisp, confident easing with zero sloppy wobble.
 */
object KMotion {
    val EmphasizedDecel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccel = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun springSnappy(reduce: Boolean) = if (reduce) {
        tween<Float>(durationMillis = 90)
    } else {
        spring(dampingRatio = 0.90f, stiffness = 560f)
    }

    fun springWindow(reduce: Boolean) = if (reduce) {
        tween<Float>(durationMillis = 100)
    } else {
        spring(dampingRatio = 0.92f, stiffness = 460f)
    }

    fun springBounce(reduce: Boolean) = if (reduce) {
        tween<Float>(durationMillis = 90)
    } else {
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 480f)
    }

    fun dpSpring(reduce: Boolean) = if (reduce) {
        tween<Dp>(durationMillis = 90)
    } else {
        spring(dampingRatio = 0.92f, stiffness = 500f)
    }

    fun intDuration(reduce: Boolean, normalMs: Int = 220) = if (reduce) 80 else normalMs
}

fun Modifier.kithGlass(
    radius: Dp = 18.dp,
    fill: Color = K.glassCard,
    borderAlpha: Float = 0.18f,
    topHighlightAlpha: Float = 0.30f
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(fill)
        .border(
            width = 0.9.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = topHighlightAlpha),
                    Color.White.copy(alpha = borderAlpha * 0.42f),
                    Color.White.copy(alpha = borderAlpha * 0.16f)
                )
            ),
            shape = shape
        )
}

fun Modifier.springClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.94f,
    haptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 620f),
        label = "press_scale"
    )
    val haptics = LocalHapticFeedback.current
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interaction,
            indication = null
        ) {
            if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/**
 * Lightweight, zero-dependency persistence layer for preferences, wallpaper framing,
 * terminal command history, and desktop window workspace state.
 */
object KithPrefs {
    private const val FILE = "kith"
    private const val KEY_PINS = "pins"
    private const val KEY_WALLPAPER = "wallpaper"
    private const val KEY_WP_USE_CUSTOM = "wp_use_custom"
    private const val KEY_WP_CUSTOM_PATH = "wp_custom_path"
    private const val KEY_WP_SCALE_MODE = "wp_scale_mode"
    private const val KEY_WP_ZOOM = "wp_zoom"
    private const val KEY_WP_PAN_X = "wp_pan_x"
    private const val KEY_WP_PAN_Y = "wp_pan_y"
    private const val KEY_WP_SCRIM = "wp_scrim"
    private const val KEY_ACCENT = "accent"
    private const val KEY_LAYOUT = "layout_mode"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_SETUP_DONE = "setup_done"
    private const val KEY_DESKTOP_WIDGET = "desktop_widget"
    private const val KEY_TERM_HISTORY = "term_history_v2"
    private const val KEY_ACTIVE_SPACE = "active_space"
    private const val KEY_WINDOWS = "desktop_windows_v2"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun loadPins(c: Context): List<String> =
        (sp(c).getString(KEY_PINS, "") ?: "").split(",").filter { it.isNotEmpty() }.take(4)

    fun togglePin(c: Context, cur: List<String>, pkg: String, maxPins: Int = 4): List<String> {
        val next = if (pkg in cur) cur - pkg else (cur + pkg).takeLast(maxPins)
        sp(c).edit().putString(KEY_PINS, next.joinToString(",")).apply()
        return next
    }

    fun loadWallpaperConfig(c: Context): WallpaperConfig {
        val p = sp(c)
        val path = p.getString(KEY_WP_CUSTOM_PATH, null)
        val exists = !path.isNullOrBlank() && java.io.File(path).isFile
        return WallpaperConfig(
            preset = WallpaperPreset.fromId(p.getString(KEY_WALLPAPER, WallpaperPreset.SEQUOIA_DUSK.id)),
            useCustom = p.getBoolean(KEY_WP_USE_CUSTOM, false) && exists,
            customPath = if (exists) path else null,
            scaleMode = WallpaperScaleMode.fromId(p.getString(KEY_WP_SCALE_MODE, WallpaperScaleMode.FILL.id)),
            zoom = p.getFloat(KEY_WP_ZOOM, 1f).coerceIn(1f, 2.6f),
            panX = p.getFloat(KEY_WP_PAN_X, 0f).coerceIn(-1f, 1f),
            panY = p.getFloat(KEY_WP_PAN_Y, 0f).coerceIn(-1f, 1f),
            scrim = p.getFloat(KEY_WP_SCRIM, 0.24f).coerceIn(0f, 0.72f)
        )
    }

    fun saveWallpaperConfig(c: Context, cfg: WallpaperConfig) {
        sp(c).edit()
            .putString(KEY_WALLPAPER, cfg.preset.id)
            .putBoolean(KEY_WP_USE_CUSTOM, cfg.useCustom)
            .putString(KEY_WP_CUSTOM_PATH, cfg.customPath)
            .putString(KEY_WP_SCALE_MODE, cfg.scaleMode.id)
            .putFloat(KEY_WP_ZOOM, cfg.zoom)
            .putFloat(KEY_WP_PAN_X, cfg.panX)
            .putFloat(KEY_WP_PAN_Y, cfg.panY)
            .putFloat(KEY_WP_SCRIM, cfg.scrim)
            .apply()
    }

    fun loadAccent(c: Context): AccentPreset =
        AccentPreset.fromId(sp(c).getString(KEY_ACCENT, AccentPreset.AMBER.id))

    fun saveAccent(c: Context, accent: AccentPreset) {
        sp(c).edit().putString(KEY_ACCENT, accent.id).apply()
    }

    fun loadLayoutMode(c: Context): LayoutMode =
        LayoutMode.fromId(sp(c).getString(KEY_LAYOUT, LayoutMode.AUTO.id))

    fun saveLayoutMode(c: Context, mode: LayoutMode) {
        sp(c).edit().putString(KEY_LAYOUT, mode.id).apply()
    }

    fun loadReduceMotion(c: Context): Boolean = sp(c).getBoolean(KEY_REDUCE_MOTION, false)

    fun saveReduceMotion(c: Context, value: Boolean) {
        sp(c).edit().putBoolean(KEY_REDUCE_MOTION, value).apply()
    }

    fun loadSetupDone(c: Context): Boolean = sp(c).getBoolean(KEY_SETUP_DONE, false)

    fun saveSetupDone(c: Context, value: Boolean) {
        sp(c).edit().putBoolean(KEY_SETUP_DONE, value).apply()
    }

    fun loadDesktopWidget(c: Context): Boolean = sp(c).getBoolean(KEY_DESKTOP_WIDGET, true)

    fun saveDesktopWidget(c: Context, value: Boolean) {
        sp(c).edit().putBoolean(KEY_DESKTOP_WIDGET, value).apply()
    }

    fun loadActiveSpace(c: Context): Int = sp(c).getInt(KEY_ACTIVE_SPACE, 0).coerceIn(0, 2)

    fun saveActiveSpace(c: Context, space: Int) {
        sp(c).edit().putInt(KEY_ACTIVE_SPACE, space.coerceIn(0, 2)).apply()
    }

    fun loadTerminalHistory(c: Context): List<String> =
        (sp(c).getString(KEY_TERM_HISTORY, "") ?: "")
            .split("\u001E")
            .filter { it.isNotBlank() }
            .takeLast(80)

    fun saveTerminalHistory(c: Context, history: List<String>) {
        sp(c).edit().putString(KEY_TERM_HISTORY, history.takeLast(80).joinToString("\u001E")).apply()
    }

    fun saveWindows(c: Context, windows: List<DesktopWindowState>) {
        val serialized = windows.joinToString("\n") { w ->
            listOf(
                w.kind.id,
                w.xDp.toString(),
                w.yDp.toString(),
                w.wDp.toString(),
                w.hDp.toString(),
                if (w.minimized) "1" else "0",
                if (w.maximized) "1" else "0",
                w.space.toString()
            ).joinToString("|")
        }
        sp(c).edit().putString(KEY_WINDOWS, serialized).apply()
    }

    fun loadWindows(c: Context): List<DesktopWindowState> {
        val raw = sp(c).getString(KEY_WINDOWS, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 8) return@mapNotNull null
            val kind = AppKind.fromId(parts[0]) ?: return@mapNotNull null
            DesktopWindowState(
                kind = kind,
                title = kind.title,
                xDp = parts[1].toFloatOrNull() ?: 40f,
                yDp = parts[2].toFloatOrNull() ?: 24f,
                wDp = (parts[3].toFloatOrNull() ?: 560f).coerceAtLeast(300f),
                hDp = (parts[4].toFloatOrNull() ?: 340f).coerceAtLeast(180f),
                minimized = parts[5] == "1",
                maximized = parts[6] == "1",
                space = (parts[7].toIntOrNull() ?: 0).coerceIn(0, 2)
            )
        }
    }
}
