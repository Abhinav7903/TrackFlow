package com.trackflow.app.data.media

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Provider artwork is often delivered only as a Bitmap. TrackFlow persists it
 * privately so the dashboard and history can render it offline. When a public
 * URL is missing, the sync engine uploads this cached file to the connected
 * repository and publishes the resulting URL.
 */
class ArtworkStore(context: Context) {

    private val directory = File(context.filesDir, "artwork").apply { mkdirs() }

    suspend fun save(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val scaled = if (bitmap.width > 640 || bitmap.height > 640) {
                val ratio = 640f / maxOf(bitmap.width, bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val bytes = java.io.ByteArrayOutputStream().use { stream ->
                scaled.compress(Bitmap.CompressFormat.PNG, 90, stream)
                stream.toByteArray()
            }
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
                .take(24)
            val file = File(directory, "$hash.png")
            if (!file.exists()) file.writeBytes(bytes)
            file.absolutePath
        }.getOrNull()
    }

    fun exists(path: String?): Boolean = path != null && File(path).exists()

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        directory.listFiles()?.forEach { it.delete() }
    }
}
