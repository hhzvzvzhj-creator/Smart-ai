package com.example.data.image

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class LocalImageFilter(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid HDR"),
    CYBER_NEON("Cyber Blue"),
    VIOLET_GLOW("Violet Aura"),
    NOIR("Noir B&W"),
    WARM_GOLD("Warm Gold"),
    ARCTIC("Arctic Cool"),
    SEPIA("Vintage"),
}

object LocalImageProcessor {

    suspend fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun applyFilter(
        source: Bitmap,
        filter: LocalImageFilter,
        brightness: Float = 0f, // -60..60
        contrast: Float = 1f,   // 0.6..1.6
    ): Bitmap = withContext(Dispatchers.Default) {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val matrix = ColorMatrix()

        // Apply base filter
        when (filter) {
            LocalImageFilter.ORIGINAL -> Unit
            LocalImageFilter.VIVID -> {
                matrix.setSaturation(1.45f)
            }
            LocalImageFilter.CYBER_NEON -> {
                matrix.set(
                    floatArrayOf(
                        0.85f, 0f, 0.15f, 0f, -10f,
                        0.05f, 1.08f, 0.15f, 0f, 8f,
                        0.15f, 0.2f, 1.32f, 0f, 22f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            }
            LocalImageFilter.VIOLET_GLOW -> {
                matrix.set(
                    floatArrayOf(
                        1.18f, 0.05f, 0.12f, 0f, 12f,
                        0f, 0.88f, 0.08f, 0f, -5f,
                        0.2f, 0.08f, 1.3f, 0f, 22f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            }
            LocalImageFilter.NOIR -> {
                matrix.setSaturation(0f)
                val highContrast = ColorMatrix(
                    floatArrayOf(
                        1.25f, 0f, 0f, 0f, -20f,
                        0f, 1.25f, 0f, 0f, -20f,
                        0f, 0f, 1.25f, 0f, -20f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                matrix.postConcat(highContrast)
            }
            LocalImageFilter.WARM_GOLD -> {
                matrix.set(
                    floatArrayOf(
                        1.18f, 0.06f, 0f, 0f, 16f,
                        0.03f, 1.06f, 0f, 0f, 8f,
                        0f, 0f, 0.85f, 0f, -12f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            }
            LocalImageFilter.ARCTIC -> {
                matrix.set(
                    floatArrayOf(
                        0.9f, 0f, 0.08f, 0f, -8f,
                        0.05f, 1.02f, 0.08f, 0f, 6f,
                        0.1f, 0.12f, 1.25f, 0f, 16f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            }
            LocalImageFilter.SEPIA -> {
                matrix.set(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 0f,
                        0.349f, 0.686f, 0.168f, 0f, 0f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            }
        }

        // Apply brightness & contrast adjustments
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        matrix.postConcat(bcMatrix)

        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        output
    }

    suspend fun saveToInternalHistory(context: Context, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "studio_history").apply { mkdirs() }
                val file = File(dir, "smart_ai_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                file.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun saveToGallery(context: Context, bitmap: Bitmap, title: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val filename = "SmartAI_${System.currentTimeMillis()}.jpg"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.TITLE, title)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/SmartAI"
                        )
                    }
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values,
                ) ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry."))

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun shareText(context: Context, text: String, subject: String = "Shared from Smart AI") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }
}
