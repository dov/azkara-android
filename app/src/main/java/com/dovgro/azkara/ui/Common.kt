package com.dovgro.azkara.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dovgro.azkara.core.Card
import com.dovgro.azkara.core.HebrewCalendar
import com.dovgro.azkara.core.HebrewFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val civil = DateTimeFormatter.ofPattern("dd.MM.yyyy")
fun civilDate(d: LocalDate): String = civil.format(d)

fun hebrewDateOf(d: LocalDate): String = HebrewFormat.format(HebrewCalendar.fromGregorian(d))

/** "יום השנה: כ״ח בחשוון תשפ״ז · בעוד 14 ימים" (null when the card has no date). */
fun yahrzeitLine(card: Card, today: LocalDate): String? {
    val next = card.nextYahrzeit(today) ?: return null
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, next)
    val rel = when (days) {
        0L -> "היום"
        1L -> "מחר (מתחיל הערב)"
        2L -> "בעוד יומיים"
        else -> "בעוד $days ימים"
    }
    return "יום השנה: ${hebrewDateOf(next)} · $rel"
}

@Composable
fun BitmapFromFile(file: File, key: Any, sample: Int, modifier: Modifier, content: @Composable (ImageBitmap?) -> Unit) {
    val bmp by produceState<ImageBitmap?>(null, key) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    content(bmp)
}

/** Photo of the deceased, or a monogram (first letter of the name) when there is none. */
@Composable
fun Portrait(card: Card, file: File, modifier: Modifier) {
    if (card.hasPhoto) {
        BitmapFromFile(file, card.id to card.updatedAt, 2, modifier) { bmp ->
            if (bmp != null) Image(bmp, null, modifier, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        }
    } else {
        Monogram(card.name, modifier)
    }
}

@Composable
fun Monogram(name: String, modifier: Modifier) {
    val letter = name.firstOrNull { it in 'א'..'ת' }?.toString() ?: "✡"
    Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Text(
            letter, fontFamily = FrankRuehl, fontWeight = FontWeight.Bold, fontSize = 72.sp,
            color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.alpha(0.8f),
        )
    }
}

@Composable
fun UriImage(uri: Uri, modifier: Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                }?.asImageBitmap()
            }.getOrNull()
        }
    }
    bmp?.let { Image(it, null, modifier, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) }
        ?: Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
}
