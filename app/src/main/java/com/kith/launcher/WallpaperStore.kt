package com.kith.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Safe, memory-bounded custom wallpaper importer and loader.
 * Handles EXIF rotation, downsampling (max 2560px edge), and app-private storage.
 */
object WallpaperStore {
    private const val DIR = "wallpapers"
    private const val FILE_NAME = "custom_wallpaper.jpg"
    private const val MAX_EDGE = 2560

    private fun targetFile(ctx: Context): File =
        File(File(ctx.filesDir, DIR).apply { mkdirs() }, FILE_NAME)

    suspend fun importFromUri(ctx: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = ctx.contentResolver
            // 1. Copy stream to a temp file so both ExifInterface and BitmapFactory can seek safely
            val tmp = File(ctx.cacheDir, "wp_import_tmp")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output -> input.copyTo(output) }
            } ?: error("Unable to read selected image")

            try {
                // 2. Read dimensions without allocating pixels
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmp.path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Unsupported image file")

                var sample = 1
                var longest = maxOf(bounds.outWidth, bounds.outHeight)
                while (longest / sample > MAX_EDGE) {
                    sample *= 2
                }

                // 3. Decode downsampled bitmap
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = BitmapFactory.decodeFile(tmp.path, opts) ?: error("Failed to decode image")

                // 4. Apply EXIF orientation if present
                val orientation = runCatching {
                    ExifInterface(tmp.path).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                }

                val oriented = if (!matrix.isIdentity) {
                    Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }

                // 5. Persist cleanly to app-private storage
                val outFile = targetFile(ctx)
                val outTmp = File(outFile.parentFile, "$FILE_NAME.tmp")
                FileOutputStream(outTmp).use { out ->
                    oriented.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                oriented.recycle()
                if (!outTmp.renameTo(outFile)) {
                    outTmp.copyTo(outFile, overwrite = true)
                    outTmp.delete()
                }
                outFile.absolutePath
            } finally {
                tmp.delete()
            }
        }
    }

    suspend fun loadBitmap(path: String?): ImageBitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.isFile) return@withContext null
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, opts)
            var sample = 1
            val longest = maxOf(opts.outWidth, opts.outHeight)
            while (longest / sample > MAX_EDGE) sample *= 2
            BitmapFactory.decodeFile(
                file.path,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )?.asImageBitmap()
        }.getOrNull()
    }

    fun clearCustom(ctx: Context) {
        runCatching { targetFile(ctx).delete() }
    }
}
