package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

object AvatarImageHelper {
    const val MAX_CLOUD_AVATAR_CHARS = 24_576
    private const val TARGET_AVATAR_PX = 144
    private const val MAX_JPEG_BYTES = 16_000

    suspend fun processPickedAvatarUri(context: Context, uriString: String): String =
        withContext(Dispatchers.IO) {
            val trimmed = uriString.trim()
            if (trimmed.isBlank()) return@withContext ""
            if (trimmed.startsWith("data:image/")) {
                return@withContext if (trimmed.length <= MAX_CLOUD_AVATAR_CHARS) trimmed else ""
            }
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return@withContext trimmed.take(MAX_CLOUD_AVATAR_CHARS)
            }

            val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return@withContext ""
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext ""
            }

            val sampleSize = computeInSampleSize(
                width = bounds.outWidth,
                height = bounds.outHeight,
                reqWidth = TARGET_AVATAR_PX * 2,
                reqHeight = TARGET_AVATAR_PX * 2
            )

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext ""

            var oriented: Bitmap? = null
            var squared: Bitmap? = null
            var scaled: Bitmap? = null
            try {
                oriented = applyExifOrientation(decoded, orientation)
                val side = min(oriented.width, oriented.height).coerceAtLeast(1)
                val left = ((oriented.width - side) / 2).coerceAtLeast(0)
                val top = ((oriented.height - side) / 2).coerceAtLeast(0)
                squared = if (left == 0 && top == 0 && oriented.width == side && oriented.height == side) {
                    oriented
                } else {
                    Bitmap.createBitmap(oriented, left, top, side, side)
                }
                scaled = if (squared.width == TARGET_AVATAR_PX && squared.height == TARGET_AVATAR_PX) {
                    squared
                } else {
                    Bitmap.createScaledBitmap(squared, TARGET_AVATAR_PX, TARGET_AVATAR_PX, true)
                }

                val qualities = intArrayOf(72, 64, 54, 44, 34)
                var bestBytes: ByteArray? = null
                for (q in qualities) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
                    val bytes = baos.toByteArray()
                    bestBytes = bytes
                    if (bytes.size <= MAX_JPEG_BYTES) break
                }

                val finalBytes = bestBytes ?: return@withContext ""
                val b64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
                val dataUri = "data:image/jpeg;base64,$b64"
                if (dataUri.length <= MAX_CLOUD_AVATAR_CHARS) dataUri else ""
            } finally {
                if (scaled != null && scaled !== squared && scaled !== oriented && scaled !== decoded) {
                    scaled.recycle()
                }
                if (squared != null && squared !== oriented && squared !== decoded) {
                    squared.recycle()
                }
                if (oriented != null && oriented !== decoded) {
                    oriented.recycle()
                }
                if (!decoded.isRecycled && decoded !== scaled) {
                    decoded.recycle()
                }
            }
        }

    fun decodeAvatarModel(uriString: String): Any? {
        val clean = uriString.trim()
        if (clean.isBlank()) return null
        if (clean.startsWith("data:image/") && clean.contains(";base64,")) {
            val b64 = clean.substringAfter(";base64,", "")
            if (b64.isBlank()) return null
            return runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
        }
        return clean
    }

    private fun computeInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
