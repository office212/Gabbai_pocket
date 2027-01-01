package com.pocketshul.gabbai.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File

/** Header images and logos for personal themes. Names are content hashes, so the same picture is stored once. */
class ImageStore(private val context: Context) {
    private val folder get() = File(context.filesDir, "images").apply { mkdirs() }

    fun file(name: String): File = File(folder, name.also { require(isValidName(it)) })

    /** Copies a picture the user chose, scaled down to what a screen needs. Null if it is not a readable image. */
    fun import(uri: Uri): String? {
        fun open() = context.contentResolver.openInputStream(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val scale = MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
        val bytes = ByteArrayOutputStream().also {
            @Suppress("DEPRECATION") bitmap.compress(Bitmap.CompressFormat.WEBP, 85, it)
        }.toByteArray()
        return write(bytes)
    }

    fun load(name: String): Bitmap? = runCatching { BitmapFactory.decodeFile(file(name).path) }.getOrNull()

    fun export(names: Collection<String>): Map<String, String> = names.distinct().mapNotNull { name ->
        runCatching { file(name).takeIf { it.exists() }?.readBytes() }.getOrNull()?.let { name to Base64.encodeToString(it, Base64.NO_WRAP) }
    }.toMap()

    /** Stores images from a backup. Each must decode as a picture and match its name. */
    fun restore(images: Map<String, String>) = images.forEach { (name, text) ->
        val bytes = runCatching { Base64.decode(text, Base64.DEFAULT) }.getOrNull() ?: return@forEach
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth in 1..MAX_SIDE * 2 && bounds.outHeight in 1..MAX_SIDE * 2 && name == nameFor(bytes)) write(bytes)
    }

    fun keepOnly(names: Set<String>) { folder.listFiles()?.filter { it.name !in names }?.forEach { it.delete() } }

    private fun write(bytes: ByteArray): String = nameFor(bytes).also { file(it).writeBytes(bytes) }
    private fun nameFor(bytes: ByteArray) = BackupCodec.sha256(bytes).take(32) + ".webp"

    companion object {
        private const val MAX_SIDE = 1600
        private val NAME = Regex("[0-9a-f]{32}\\.webp")
        fun isValidName(name: String): Boolean = NAME.matches(name)
    }
}
