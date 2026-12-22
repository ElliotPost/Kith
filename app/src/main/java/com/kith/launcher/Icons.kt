package com.kith.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Exact verified Kith Kitsune K vector mark (256x256 master geometry, audit score 100/100).
 */
private val STEM_PATH_DATA =
    "M50 32 C68 32 88 52 94 80 V206 C94 218 84 228 72 228 H54 C42 228 32 218 32 206 V50 C32 40 40 32 50 32 Z"
private val TAIL_PATH_DATA =
    "M112 126 C112 80 152 34 212 32 C220 32 225 39 223 47 C210 92 178 118 148 134 L222 208 C229 215 224 228 214 228 H176 C168 228 161 225 156 220 L112 176 Z"
private val TIP_PATH_DATA =
    "M 146.1 56.4 C 163.1 42.3 185.6 32.9 212.0 32.0 C 220.0 32.0 225.0 39.0 223.0 47.0 C 217.3 66.8 207.9 82.9 196.6 96.1 Q 188.0 68.0 146.1 56.4 Z"

@Composable
fun KithLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    monochrome: Color? = null
) {
    val stem = androidx.compose.runtime.remember { PathParser().parsePathString(STEM_PATH_DATA).toPath() }
    val tail = androidx.compose.runtime.remember { PathParser().parsePathString(TAIL_PATH_DATA).toPath() }
    val tip = androidx.compose.runtime.remember { PathParser().parsePathString(TIP_PATH_DATA).toPath() }
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 256f
        scale(s, s, pivot = Offset.Zero) {
            if (monochrome != null) {
                drawPath(stem, color = monochrome)
                drawPath(tail, color = monochrome)
            } else {
                drawPath(
                    stem,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFFC2D4EA)),
                        start = Offset(32f, 32f),
                        end = Offset(94f, 228f)
                    )
                )
                drawPath(
                    tail,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFF25C1F), Color(0xFFFF9A44), Color(0xFFFFCF91)),
                        start = Offset(112f, 184f),
                        end = Offset(222f, 34f)
                    )
                )
                drawPath(tip, color = Color(0xE0FFF4E5))
            }
        }
    }
}

@Composable
fun KithAppTile(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A263C), Color(0xFF0D1422), Color(0xFF06090F))
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x4DFF9E4A), Color.Transparent),
                        center = Offset(this.size.width * 0.72f, this.size.height * 0.28f),
                        radius = this.size.width * 0.65f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x3838BDF8), Color.Transparent),
                        center = Offset(this.size.width * 0.20f, this.size.height * 0.82f),
                        radius = this.size.width * 0.62f
                    )
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        KithLogoMark(size = size * 0.72f)
    }
}

// ---------------------------------------------------------------------------
// macOS-grade squircle app icons for Dock, Desktop, and Mobile Launcher
// ---------------------------------------------------------------------------

@Composable
private fun SquircleIconBase(
    size: Dp,
    bgBrush: Brush,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun RootfileSquircle(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    SquircleIconBase(
        size = size,
        modifier = modifier,
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF4FB3FF), Color(0xFF1D74F5), Color(0xFF1252C2)))
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            // Back folder flap
            val back = Path().apply {
                moveTo(0f, h * 0.22f)
                lineTo(w * 0.36f, h * 0.22f)
                lineTo(w * 0.46f, h * 0.34f)
                lineTo(w, h * 0.34f)
                lineTo(w, h * 0.88f)
                lineTo(0f, h * 0.88f)
                close()
            }
            drawPath(back, color = Color(0xFFE0F2FE).copy(alpha = 0.88f))
            // Front folder sheet
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFD8ECFF))),
                topLeft = Offset(0f, h * 0.42f),
                size = Size(w, h * 0.48f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
            // Subtle Finder line accent
            drawLine(
                color = Color(0xFF1D74F5).copy(alpha = 0.45f),
                start = Offset(w * 0.26f, h * 0.66f),
                end = Offset(w * 0.74f, h * 0.66f),
                strokeWidth = w * 0.06f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun CodehubSquircle(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    SquircleIconBase(
        size = size,
        modifier = modifier,
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.20f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            // Left angle bracket <
            val left = Path().apply {
                moveTo(w * 0.30f, h * 0.24f)
                lineTo(w * 0.08f, h * 0.50f)
                lineTo(w * 0.30f, h * 0.76f)
            }
            // Right angle bracket >
            val right = Path().apply {
                moveTo(w * 0.70f, h * 0.24f)
                lineTo(w * 0.92f, h * 0.50f)
                lineTo(w * 0.70f, h * 0.76f)
            }
            drawPath(left, color = Color(0xFF38BDF8), style = stroke)
            drawPath(right, color = Color(0xFF60A5FA), style = stroke)
            // Amber slash /
            drawLine(
                brush = Brush.linearGradient(listOf(Color(0xFFFFCF91), Color(0xFFFF7E36))),
                start = Offset(w * 0.58f, h * 0.16f),
                end = Offset(w * 0.42f, h * 0.84f),
                strokeWidth = w * 0.10f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun TerminalSquircle(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    SquircleIconBase(
        size = size,
        modifier = modifier,
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF272C36), Color(0xFF101319)))
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.20f)) {
            val w = this.size.width
            val h = this.size.height
            val chevron = Path().apply {
                moveTo(w * 0.12f, h * 0.24f)
                lineTo(w * 0.44f, h * 0.50f)
                lineTo(w * 0.12f, h * 0.76f)
            }
            drawPath(
                chevron,
                brush = Brush.linearGradient(listOf(Color(0xFF4ADE80), Color(0xFF2DD4BF))),
                style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(
                color = Color(0xFFF1F5F9),
                start = Offset(w * 0.54f, h * 0.74f),
                end = Offset(w * 0.88f, h * 0.74f),
                strokeWidth = w * 0.12f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun AppsSquircle(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    SquircleIconBase(
        size = size,
        modifier = modifier,
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.22f)) {
            val w = this.size.width
            val colors = listOf(
                Color(0xFFFF9A44), Color(0xFF38BDF8), Color(0xFFC084FC),
                Color(0xFF4ADE80), Color(0xFFF1F5F9), Color(0xFFFACC15),
                Color(0xFFFB7185), Color(0xFF2DD4BF), Color(0xFF60A5FA)
            )
            val gap = w * 0.10f
            val cell = (w - gap * 2f) / 3f
            var idx = 0
            for (r in 0..2) {
                for (c in 0..2) {
                    drawRoundRect(
                        color = colors[idx++],
                        topLeft = Offset(c * (cell + gap), r * (cell + gap)),
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(cell * 0.30f, cell * 0.30f)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSquircle(size: Dp = 48.dp, modifier: Modifier = Modifier) {
    SquircleIconBase(
        size = size,
        modifier = modifier,
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B)))
    ) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.22f)) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.10f
            // Two refined slider tracks
            drawLine(Color.White.copy(alpha = 0.38f), Offset(w * 0.08f, h * 0.32f), Offset(w * 0.92f, h * 0.32f), sw, StrokeCap.Round)
            drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.66f, h * 0.32f))
            drawLine(Color.White.copy(alpha = 0.38f), Offset(w * 0.08f, h * 0.68f), Offset(w * 0.92f, h * 0.68f), sw, StrokeCap.Round)
            drawCircle(Color(0xFFFF9A44), radius = w * 0.15f, center = Offset(w * 0.34f, h * 0.68f))
        }
    }
}

// ---------------------------------------------------------------------------
// Crisp geometric SF-Symbols-inspired UI icons (consistent stroke weight)
// ---------------------------------------------------------------------------

enum class KIcon {
    SEARCH, SLIDERS, HOME, FOLDER, CODE, TERMINAL, APPS,
    BACK, FORWARD, REFRESH, PLUS, TRASH, EDIT, DOWNLOAD,
    CLOSE, CHECK, UNDO, WRAP, SORT, LIST, GRID, PIN,
    INFO, STOP, FILE, IMAGE, VIDEO, AUDIO, ARCHIVE,
    DOWNLOADS, DOCS, CAMERA, CHEVRON_RIGHT, COPY, SPARK
}

@Composable
fun KGlyph(
    icon: KIcon,
    color: Color = K.text,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
    strokeRatio: Float = 0.10f,
    contentDescription: String? = null
) {
    val a11yMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else modifier
    Canvas(modifier = a11yMod.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * strokeRatio).coerceAtLeast(1.4f)
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            KIcon.SEARCH -> {
                drawCircle(color, radius = w * 0.28f, center = Offset(w * 0.43f, h * 0.43f), style = st)
                drawLine(color, Offset(w * 0.64f, h * 0.64f), Offset(w * 0.86f, h * 0.86f), sw, StrokeCap.Round)
            }
            KIcon.SLIDERS -> {
                drawLine(color, Offset(w * 0.14f, h * 0.32f), Offset(w * 0.86f, h * 0.32f), sw, StrokeCap.Round)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.62f, h * 0.32f))
                drawLine(color, Offset(w * 0.14f, h * 0.68f), Offset(w * 0.86f, h * 0.68f), sw, StrokeCap.Round)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.36f, h * 0.68f))
            }
            KIcon.HOME -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.48f)
                }
                drawPath(p, color, style = st)
                val b = Path().apply {
                    moveTo(w * 0.24f, h * 0.45f)
                    lineTo(w * 0.24f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.45f)
                }
                drawPath(b, color, style = st)
            }
            KIcon.FOLDER -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.26f)
                    lineTo(w * 0.40f, h * 0.26f)
                    lineTo(w * 0.48f, h * 0.36f)
                    lineTo(w * 0.88f, h * 0.36f)
                    lineTo(w * 0.88f, h * 0.80f)
                    lineTo(w * 0.12f, h * 0.80f)
                    close()
                }
                drawPath(p, color, style = st)
            }
            KIcon.CODE -> {
                val l = Path().apply {
                    moveTo(w * 0.34f, h * 0.26f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.34f, h * 0.74f)
                }
                val r = Path().apply {
                    moveTo(w * 0.66f, h * 0.26f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.66f, h * 0.74f)
                }
                drawPath(l, color, style = st)
                drawPath(r, color, style = st)
                drawLine(color, Offset(w * 0.55f, h * 0.20f), Offset(w * 0.45f, h * 0.80f), sw, StrokeCap.Round)
            }
            KIcon.TERMINAL -> {
                val c = Path().apply {
                    moveTo(w * 0.18f, h * 0.28f)
                    lineTo(w * 0.46f, h * 0.50f)
                    lineTo(w * 0.18f, h * 0.72f)
                }
                drawPath(c, color, style = st)
                drawLine(color, Offset(w * 0.52f, h * 0.72f), Offset(w * 0.82f, h * 0.72f), sw, StrokeCap.Round)
            }
            KIcon.APPS -> {
                val g = w * 0.14f
                val sz = (w - g * 3f) / 2f
                for (r in 0..1) for (c in 0..1) {
                    drawRoundRect(
                        color,
                        topLeft = Offset(g + c * (sz + g), g + r * (sz + g)),
                        size = Size(sz, sz),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                        style = st
                    )
                }
            }
            KIcon.BACK -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.20f)
                    lineTo(w * 0.30f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.80f)
                }
                drawPath(p, color, style = st)
            }
            KIcon.FORWARD, KIcon.CHEVRON_RIGHT -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.20f)
                    lineTo(w * 0.70f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.80f)
                }
                drawPath(p, color, style = st)
            }
            KIcon.REFRESH -> {
                drawArc(color, startAngle = -35f, sweepAngle = 290f, useCenter = false, topLeft = Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.64f, h * 0.64f), style = st)
                val arrow = Path().apply {
                    moveTo(w * 0.68f, h * 0.14f)
                    lineTo(w * 0.84f, h * 0.32f)
                    lineTo(w * 0.64f, h * 0.34f)
                }
                drawPath(arrow, color, style = st)
            }
            KIcon.PLUS -> {
                drawLine(color, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.82f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), sw, StrokeCap.Round)
            }
            KIcon.CLOSE -> {
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
            }
            KIcon.CHECK -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.52f)
                    lineTo(w * 0.40f, h * 0.74f)
                    lineTo(w * 0.82f, h * 0.26f)
                }
                drawPath(p, color, style = st)
            }
            KIcon.TRASH -> {
                drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), sw, StrokeCap.Round)
                val b = Path().apply {
                    moveTo(w * 0.24f, h * 0.28f)
                    lineTo(w * 0.28f, h * 0.84f)
                    lineTo(w * 0.72f, h * 0.84f)
                    lineTo(w * 0.76f, h * 0.28f)
                }
                drawPath(b, color, style = st)
            }
            KIcon.EDIT -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.80f)
                    lineTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.68f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.32f)
                    lineTo(w * 0.42f, h * 0.74f)
                    close()
                }
                drawPath(p, color, style = st)
            }
            KIcon.DOWNLOAD, KIcon.DOWNLOADS -> {
                drawLine(color, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.64f), sw, StrokeCap.Round)
                val a = Path().apply {
                    moveTo(w * 0.30f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.70f, h * 0.46f)
                }
                drawPath(a, color, style = st)
                drawLine(color, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.80f, h * 0.82f), sw, StrokeCap.Round)
            }
            KIcon.UNDO -> {
                val a = Path().apply {
                    moveTo(w * 0.36f, h * 0.22f)
                    lineTo(w * 0.16f, h * 0.40f)
                    lineTo(w * 0.36f, h * 0.58f)
                }
                drawPath(a, color, style = st)
                drawArc(color, startAngle = -90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.24f, h * 0.40f), size = Size(w * 0.58f, h * 0.42f), style = st)
                drawLine(color, Offset(w * 0.18f, h * 0.40f), Offset(w * 0.54f, h * 0.40f), sw, StrokeCap.Round)
            }
            KIcon.WRAP -> {
                drawLine(color, Offset(w * 0.14f, h * 0.26f), Offset(w * 0.86f, h * 0.26f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.14f, h * 0.52f), Offset(w * 0.72f, h * 0.52f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.14f, h * 0.76f), Offset(w * 0.44f, h * 0.76f), sw, StrokeCap.Round)
                drawArc(color, startAngle = -90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.58f, h * 0.52f), size = Size(w * 0.28f, h * 0.24f), style = st)
            }
            KIcon.SORT -> {
                drawLine(color, Offset(w * 0.16f, h * 0.28f), Offset(w * 0.84f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.76f, h * 0.52f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.36f, h * 0.76f), Offset(w * 0.64f, h * 0.76f), sw, StrokeCap.Round)
            }
            KIcon.LIST -> {
                for (y in listOf(0.26f, 0.50f, 0.74f)) {
                    drawCircle(color, radius = sw * 0.65f, center = Offset(w * 0.20f, h * y))
                    drawLine(color, Offset(w * 0.36f, h * y), Offset(w * 0.84f, h * y), sw, StrokeCap.Round)
                }
            }
            KIcon.GRID -> {
                val g = w * 0.14f
                val sz = (w - g * 3f) / 2f
                for (r in 0..1) for (c in 0..1) {
                    drawRoundRect(color, Offset(g + c * (sz + g), g + r * (sz + g)), Size(sz, sz), CornerRadius(w * 0.08f, w * 0.08f), style = st)
                }
            }
            KIcon.PIN -> {
                val p = Path().apply {
                    moveTo(w * 0.36f, h * 0.18f)
                    lineTo(w * 0.64f, h * 0.18f)
                    lineTo(w * 0.58f, h * 0.46f)
                    lineTo(w * 0.74f, h * 0.58f)
                    lineTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.46f)
                    close()
                }
                drawPath(p, color, style = st)
                drawLine(color, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.86f), sw, StrokeCap.Round)
            }
            KIcon.INFO -> {
                drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.50f), style = st)
                drawCircle(color, radius = sw * 0.6f, center = Offset(w * 0.50f, h * 0.33f))
                drawLine(color, Offset(w * 0.50f, h * 0.47f), Offset(w * 0.50f, h * 0.70f), sw, StrokeCap.Round)
            }
            KIcon.STOP -> {
                drawRoundRect(color, Offset(w * 0.24f, h * 0.24f), Size(w * 0.52f, h * 0.52f), CornerRadius(w * 0.10f, w * 0.10f))
            }
            KIcon.FILE, KIcon.DOCS -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.14f)
                    lineTo(w * 0.58f, h * 0.14f)
                    lineTo(w * 0.78f, h * 0.34f)
                    lineTo(w * 0.78f, h * 0.86f)
                    lineTo(w * 0.22f, h * 0.86f)
                    close()
                }
                drawPath(p, color, style = st)
                drawLine(color, Offset(w * 0.58f, h * 0.14f), Offset(w * 0.58f, h * 0.34f), sw, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, h * 0.34f), Offset(w * 0.78f, h * 0.34f), sw, StrokeCap.Round)
            }
            KIcon.IMAGE -> {
                drawRoundRect(color, Offset(w * 0.14f, h * 0.20f), Size(w * 0.72f, h * 0.60f), CornerRadius(w * 0.10f, w * 0.10f), style = st)
                drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.34f, h * 0.40f))
                val m = Path().apply {
                    moveTo(w * 0.20f, h * 0.74f)
                    lineTo(w * 0.46f, h * 0.50f)
                    lineTo(w * 0.64f, h * 0.66f)
                    lineTo(w * 0.74f, h * 0.56f)
                    lineTo(w * 0.84f, h * 0.74f)
                }
                drawPath(m, color, style = st)
            }
            KIcon.VIDEO, KIcon.CAMERA -> {
                drawRoundRect(color, Offset(w * 0.12f, h * 0.28f), Size(w * 0.54f, h * 0.44f), CornerRadius(w * 0.10f, w * 0.10f), style = st)
                val t = Path().apply {
                    moveTo(w * 0.66f, h * 0.42f)
                    lineTo(w * 0.88f, h * 0.30f)
                    lineTo(w * 0.88f, h * 0.70f)
                    lineTo(w * 0.66f, h * 0.58f)
                    close()
                }
                drawPath(t, color, style = st)
            }
            KIcon.AUDIO -> {
                val p = Path().apply {
                    moveTo(w * 0.38f, h * 0.70f)
                    lineTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.16f)
                    lineTo(w * 0.78f, h * 0.62f)
                }
                drawPath(p, color, style = st)
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.28f, h * 0.72f), style = st)
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.68f, h * 0.64f), style = st)
            }
            KIcon.ARCHIVE -> {
                drawRoundRect(color, Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.64f), CornerRadius(w * 0.10f, w * 0.10f), style = st)
                drawLine(color, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.56f), sw, StrokeCap.Round)
                drawRoundRect(color, Offset(w * 0.40f, h * 0.50f), Size(w * 0.20f, h * 0.18f), CornerRadius(w * 0.04f, w * 0.04f), style = st)
            }
            KIcon.COPY -> {
                drawRoundRect(color, Offset(w * 0.32f, h * 0.32f), Size(w * 0.50f, h * 0.50f), CornerRadius(w * 0.08f, w * 0.08f), style = st)
                val b = Path().apply {
                    moveTo(w * 0.68f, h * 0.32f)
                    lineTo(w * 0.68f, h * 0.20f)
                    lineTo(w * 0.18f, h * 0.20f)
                    lineTo(w * 0.18f, h * 0.68f)
                    lineTo(w * 0.32f, h * 0.68f)
                }
                drawPath(b, color, style = st)
            }
            KIcon.SPARK -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    quadraticBezierTo(w * 0.52f, h * 0.48f, w * 0.88f, h * 0.50f)
                    quadraticBezierTo(w * 0.52f, h * 0.52f, w * 0.50f, h * 0.88f)
                    quadraticBezierTo(w * 0.48f, h * 0.52f, w * 0.12f, h * 0.50f)
                    quadraticBezierTo(w * 0.48f, h * 0.48f, w * 0.50f, h * 0.12f)
                    close()
                }
                drawPath(p, color)
            }
        }
    }
}
