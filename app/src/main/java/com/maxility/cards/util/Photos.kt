package com.maxility.cards.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object Photos {
    /** Copies a picked picture into app storage, shrunk to at most [maxSize] px. Returns its path. */
    suspend fun save(context: Context, uri: Uri, name: String, maxSize: Int = 512): String? = withContext(Dispatchers.IO) {
        runCatching {
            val src = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val scale = maxSize.toFloat() / maxOf(src.width, src.height)
            val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
            val dir = File(context.filesDir, "cards").apply { mkdirs() }
            val file = File(dir, "${name}_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            file.absolutePath
        }.getOrNull()
    }
}
