package com.example.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

data class VaultStorageStats(
    val fileCount: Int,
    val totalBytes: Long
) {
    val formattedSize: String
        get() = when {
            totalBytes < 1024L -> "$totalBytes B"
            totalBytes < 1024L * 1024L -> "${totalBytes / 1024L} KB"
            else -> String.format(java.util.Locale.US, "%.1f MB", totalBytes / (1024f * 1024f))
        }
}

class VaultPhotoStorage(
    private val context: Context,
    private val crypto: VaultCryptoManager
) {
    private val appContext = context.applicationContext

    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun userVaultDir(uid: String): File {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(File(appContext.filesDir, "vault_photos"), safeUid).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun resolveSafeFile(uid: String, fileName: String): File? {
        if (fileName.isBlank() || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return null
        }
        val baseDir = userVaultDir(uid).canonicalFile
        val target = File(baseDir, fileName).canonicalFile
        if (!target.path.startsWith(baseDir.path + File.separator)) return null
        return target
    }

    fun createTempCameraUri(): Uri {
        val tempDir = File(appContext.cacheDir, "camera_temp").apply {
            if (!exists()) mkdirs()
        }
        val tempFile = File(tempDir, "capture_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun importPhotoFromUri(uid: String, uri: Uri): String = withContext(Dispatchers.IO) {
        val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected photograph.")
        val normalizedJpeg = downscaleToJpeg(rawBytes, maxDimension = 1600, quality = 88)
        val encrypted = crypto.encryptBytes(normalizedJpeg)
        val fileName = "vp_${UUID.randomUUID()}.enc"
        val outFile = resolveSafeFile(uid, fileName) ?: error("Invalid vault filename")
        outFile.writeBytes(encrypted)

        // Clean up temporary camera file if this URI was inside camera_temp
        if (uri.authority == "${appContext.packageName}.fileprovider") {
            val cacheTemp = File(appContext.cacheDir, "camera_temp")
            cacheTemp.listFiles()?.forEach { file ->
                if (uri.path?.contains(file.name) == true) {
                    file.delete()
                }
            }
        }
        fileName
    }

    suspend fun loadDecryptedBitmap(uid: String, fileName: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext null
        val cacheKey = "$uid/$fileName"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        val file = resolveSafeFile(uid, fileName) ?: return@withContext null
        if (!file.exists()) return@withContext null

        return@withContext try {
            val encrypted = file.readBytes()
            val plainBytes = crypto.decryptBytes(encrypted)
            BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size)?.also { bmp ->
                memoryCache.put(cacheKey, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deletePhotoFile(uid: String, fileName: String?) = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext
        memoryCache.remove("$uid/$fileName")
        resolveSafeFile(uid, fileName)?.delete()
    }

    suspend fun deleteAllUserPhotos(uid: String) = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        userVaultDir(uid).deleteRecursively()
    }

    suspend fun getStorageStats(uid: String): VaultStorageStats = withContext(Dispatchers.IO) {
        val files = userVaultDir(uid).listFiles()?.filter { it.isFile } ?: emptyList()
        VaultStorageStats(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() }
        )
    }

    suspend fun purgeUnreferencedFiles(uid: String, referencedFileNames: Set<String>): Int =
        withContext(Dispatchers.IO) {
            var removed = 0
            val files = userVaultDir(uid).listFiles()?.filter { it.isFile } ?: emptyList()
            files.forEach { file ->
                if (file.name !in referencedFileNames) {
                    memoryCache.remove("$uid/${file.name}")
                    if (file.delete()) removed++
                }
            }
            removed
        }

    private fun downscaleToJpeg(bytes: ByteArray, maxDimension: Int, quality: Int): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (longest / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return bytes

        val scale = maxDimension.toFloat() / max(decoded.width, decoded.height).toFloat()
        val finalBitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return ByteArrayOutputStream().use { baos ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            finalBitmap.recycle()
            baos.toByteArray()
        }
    }
}
