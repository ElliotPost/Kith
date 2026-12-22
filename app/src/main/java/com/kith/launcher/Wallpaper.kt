package com.kith.launcher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Adaptive wallpaper surface: renders either an imported custom image (with live zoom,
 * pan, Fit/Fill scaling, and scrim dimming) or one of Kith's four living procedural themes.
 */
@Composable
fun KithWallpaper(
    config: WallpaperConfig,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    overrideBitmap: ImageBitmap? = null
) {
    val loadedBitmap by produceState<ImageBitmap?>(
        initialValue = overrideBitmap,
        key1 = config.useCustom,
        key2 = config.customPath,
        key3 = overrideBitmap
    ) {
        value = overrideBitmap ?: if (config.useCustom) WallpaperStore.loadBitmap(config.customPath) else null
    }

    Box(modifier = modifier.fillMaxSize().background(K.bgDeep)) {
        val bmp = if (config.useCustom) loadedBitmap else null
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Wallpaper",
                contentScale = if (config.scaleMode == WallpaperScaleMode.FILL) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val z = config.zoom.coerceIn(1f, 2.6f)
                        scaleX = z
                        scaleY = z
                        val maxShiftX = (size.width * (z - 1f)) * 0.5f
                        val maxShiftY = (size.height * (z - 1f)) * 0.5f
                        translationX = config.panX.coerceIn(-1f, 1f) * maxShiftX
                        translationY = config.panY.coerceIn(-1f, 1f) * maxShiftY
                    }
            )
            // Subtle contrast scrim so foreground glass & text stay effortlessly readable
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = config.scrim.coerceIn(0f, 0.72f)))
            )
        } else {
            ProceduralAuroraWallpaper(
                preset = config.preset,
                reduceMotion = reduceMotion
            )
        }
    }
}

@Composable
private fun ProceduralAuroraWallpaper(
    preset: WallpaperPreset,
    reduceMotion: Boolean
) {
    val phase = if (reduceMotion) {
        0.22f
    } else {
        val transition = rememberInfiniteTransition(label = "wallpaper_drift")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        p
    }

    // Deterministic delicate starlight coordinates for calm night depth
    val stars = remember(preset.id) {
        if (!preset.showStars) emptyList()
        else {
            val rnd = Random(preset.id.hashCode())
            List(34) {
                Triple(rnd.nextFloat(), rnd.nextFloat() * 0.65f, 0.2f + rnd.nextFloat() * 0.55f)
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = phase * (2f * PI.toFloat())

        drawRect(
            brush = Brush.verticalGradient(listOf(preset.top, preset.mid, preset.bottom))
        )

        val c1 = Offset(w * (0.24f + 0.08f * cos(t)), h * (0.28f + 0.06f * sin(t)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(preset.orbA.copy(alpha = 0.36f), Color.Transparent),
                center = c1,
                radius = maxOf(w, h) * 0.68f
            ),
            center = c1,
            radius = maxOf(w, h) * 0.68f
        )

        val c2 = Offset(w * (0.78f + 0.07f * sin(t + 1.2f)), h * (0.64f + 0.07f * cos(t * 0.9f)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(preset.orbB.copy(alpha = 0.30f), Color.Transparent),
                center = c2,
                radius = maxOf(w, h) * 0.62f
            ),
            center = c2,
            radius = maxOf(w, h) * 0.62f
        )

        val c3 = Offset(w * (0.54f + 0.09f * cos(t + 2.5f)), h * (0.16f + 0.05f * sin(t * 1.1f)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(preset.orbC.copy(alpha = 0.22f), Color.Transparent),
                center = c3,
                radius = maxOf(w, h) * 0.54f
            ),
            center = c3,
            radius = maxOf(w, h) * 0.54f
        )

        if (stars.isNotEmpty()) {
            stars.forEach { (sx, sy, alpha) ->
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.45f),
                    radius = if (alpha > 0.6f) 1.8f else 1.1f,
                    center = Offset(sx * w, sy * h)
                )
            }
        }

        // Architectural horizon shadow + subtle radial vignette
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.40f)),
                startY = h * 0.60f,
                endY = h
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = maxOf(w, h) * 0.80f
            )
        )
    }
}
