package com.dovgro.azkara.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.dovgro.azkara.core.Card
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Cards live in filesDir/cards.json, photos in filesDir/photos/<id>.jpg. This is also the export layout. */
class Storage(private val context: Context) {
    private val cardsFile get() = File(context.filesDir, "cards.json")
    private val photosDir get() = File(context.filesDir, "photos").also { it.mkdirs() }

    fun photoFile(id: String) = File(photosDir, "$id.jpg")

    fun load(): List<Card> = try {
        if (cardsFile.exists()) Card.listFromJson(cardsFile.readText()) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    fun save(cards: List<Card>) {
        val tmp = File(context.filesDir, "cards.json.tmp")
        tmp.writeText(Card.listToJson(cards))
        tmp.renameTo(cardsFile)
    }

    fun deletePhoto(id: String) { photoFile(id).delete() }

    /** Decode [uri] with EXIF rotation applied, downsampled so the longer side is about [maxSide] px. */
    fun decodeOriented(uri: Uri, maxSide: Int = 2048): Bitmap? = try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        var bmp = resolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }!!
        val orientation = resolver.openInputStream(uri)!!.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        }
        if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        bmp
    } catch (e: Exception) {
        null
    }

    /** Stores [bmp] (already cropped) as the photo of [id], downscaled to at most [maxSide] px. */
    fun savePhoto(id: String, bmp: Bitmap, maxSide: Int = 1280): Boolean = try {
        val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
        val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        photoFile(id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    } catch (e: Exception) {
        false
    }

    // ------------------------------------------------------------------ backup

    fun export(cards: List<Card>, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON))
            zip.write(Card.listToJson(cards).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (c in cards) {
                val f = photoFile(c.id)
                if (c.hasPhoto && f.exists()) {
                    zip.putNextEntry(ZipEntry("photos/${c.id}.jpg"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    class ImportReport(val cards: List<Card>, val added: Int, val updated: Int, val skipped: Int)

    /** Reads a backup zip and merges it into [existing] (see [com.dovgro.azkara.core.Merge]). */
    fun import(input: InputStream, existing: List<Card>): ImportReport {
        var json: String? = null
        val photos = HashMap<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                if (e.name == BACKUP_JSON) json = zip.readBytes().toString(Charsets.UTF_8)
                else Regex("photos/([A-Za-z0-9-]{1,64})\\.jpg").matchEntire(e.name)?.let {
                    photos[it.groupValues[1]] = zip.readBytes()
                }
            }
        }
        val incoming = Card.listFromJson(json ?: error("missing $BACKUP_JSON"))
            .filter { Card.isValidId(it.id) }
        val r = com.dovgro.azkara.core.Merge.merge(existing, incoming)
        for (c in r.added + r.updated) {
            val bytes = photos[c.id]
            if (c.hasPhoto && bytes != null) photoFile(c.id).writeBytes(bytes)
        }
        // a card claiming a photo that is missing from the zip must not point at nothing
        val fixed = r.cards.map { if (it.hasPhoto && !photoFile(it.id).exists()) it.copy(hasPhoto = false) else it }
        return ImportReport(fixed, r.added.size, r.updated.size, r.skipped)
    }

    companion object { const val BACKUP_JSON = "azkara.json" }
}
