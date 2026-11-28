package com.dovgro.azkara

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import com.dovgro.azkara.core.Card
import com.dovgro.azkara.core.Paragraph
import com.dovgro.azkara.core.Prayer
import com.dovgro.azkara.core.Psalm119
import com.dovgro.azkara.data.Storage
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class CardsModel(private val app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)
    val cards = mutableStateListOf<Card>().also { it.addAll(storage.load().sortedBy { c -> c.name }) }

    private val psalm by lazy {
        Psalm119.fromJson(app.assets.open("psalm119.json").bufferedReader().use { it.readText() })
    }
    private fun template(female: Boolean) =
        app.assets.open(if (female) "prayer_female.mu" else "prayer_male.mu").bufferedReader().use { it.readText() }

    fun decodePhoto(uri: Uri): Bitmap? = storage.decodeOriented(uri)

    fun card(id: String?) = cards.firstOrNull { it.id == id }
    fun photoFile(id: String): File = storage.photoFile(id)
    fun prayer(card: Card): List<Paragraph> = Prayer.build(template(card.female), card.name, psalm)

    private fun persist() {
        cards.sortBy { it.name }
        storage.save(cards.toList())
    }

    /** Saves [card]; [newPhoto] replaces the photo, [removePhoto] deletes it. Returns the stored card. */
    fun upsert(card: Card, newPhoto: Bitmap?, removePhoto: Boolean): Card {
        var hasPhoto = card.hasPhoto
        if (removePhoto) { storage.deletePhoto(card.id); hasPhoto = false }
        if (newPhoto != null) hasPhoto = storage.savePhoto(card.id, newPhoto) || hasPhoto
        val saved = card.copy(hasPhoto = hasPhoto, updatedAt = System.currentTimeMillis())
        val i = cards.indexOfFirst { it.id == card.id }
        if (i >= 0) cards[i] = saved else cards.add(saved)
        persist()
        return saved
    }

    fun delete(id: String) {
        cards.removeAll { it.id == id }
        storage.deletePhoto(id)
        persist()
    }

    fun export(out: OutputStream, which: List<Card> = cards.toList()) = storage.export(which, out)

    fun import(input: InputStream): Storage.ImportReport {
        val r = storage.import(input, cards.toList())
        cards.clear(); cards.addAll(r.cards)
        persist()
        return r
    }
}
