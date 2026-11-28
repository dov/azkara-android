package com.dovgro.azkara.ui

import android.content.Context
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dovgro.azkara.CardsModel
import com.dovgro.azkara.core.Card
import com.dovgro.azkara.core.Face
import com.dovgro.azkara.core.Kind
import com.dovgro.azkara.core.Paragraph

private const val PREFS = "azkara"
private const val KEY_SIZE = "prayerFontSize"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerScreen(model: CardsModel, card: Card, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var size by remember { mutableFloatStateOf(prefs.getFloat(KEY_SIZE, 24f)) }
    fun setSize(v: Float) { size = v.coerceIn(16f, 44f); prefs.edit().putFloat(KEY_SIZE, size).apply() }

    // keep the screen on while reading at the grave
    val activity = ctx as? android.app.Activity
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val paragraphs = remember(card.id, card.name, card.female) { model.prayer(card) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(card.name, style = MaterialTheme.typography.titleMedium, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, S.back) } },
                actions = {
                    TextButton(onClick = { setSize(size - 2f) }) { Text(S.smaller, fontSize = 20.sp) }
                    TextButton(onClick = { setSize(size + 2f) }) { Text(S.larger, fontSize = 20.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
        ) {
            itemsIndexed(paragraphs) { _, p -> ParagraphView(p, size) }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
private fun ParagraphView(p: Paragraph, base: Float) {
    val cs = MaterialTheme.colorScheme
    val text: AnnotatedString = buildAnnotatedString {
        for (r in p.runs) {
            val headingScale = if (p.kind == Kind.Heading) 0.95f else 1f
            withStyle(
                SpanStyle(
                    fontFamily = if (r.face == Face.Aharoni) Aharoni else FrankRuehl,
                    fontWeight = if (r.bold) FontWeight.Bold else FontWeight.Normal,
                    fontSize = (base * (r.scale ?: 1f) * headingScale).sp,
                    color = when (p.kind) { Kind.Body -> cs.onBackground; Kind.Heading -> cs.secondary; Kind.Title -> cs.primary },
                )
            ) { append(r.text) }
        }
    }
    val (align, top) = when (p.kind) {
        Kind.Title -> TextAlign.Center to 4.dp
        Kind.Heading -> TextAlign.Start to 26.dp
        Kind.Body -> TextAlign.Justify to 10.dp
    }
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(top = top),
        style = TextStyle(textAlign = align, textDirection = TextDirection.Rtl, lineHeight = (base * 1.5f).sp * if (p.kind == Kind.Body) 1f else 1.2f),
    )
}
