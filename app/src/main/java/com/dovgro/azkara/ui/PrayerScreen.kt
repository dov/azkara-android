package com.dovgro.azkara.ui

import android.content.Context
import android.view.WindowManager
import android.content.res.Configuration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
private const val KEY_SPACING = "prayerLineSpacing"
private const val KEY_MARGIN = "prayerSideMarginCm"
const val DEFAULT_MARGIN_CM = 1.5f
private const val KEY_PARA = "prayerParagraphSpacing"
const val DEFAULT_PARA = 0.7f
const val DEFAULT_SIZE = 22f
const val DEFAULT_SPACING = 1.2f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerScreen(model: CardsModel, card: Card, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var size by remember { mutableFloatStateOf(prefs.getFloat(KEY_SIZE, DEFAULT_SIZE)) }
    var spacing by remember { mutableFloatStateOf(prefs.getFloat(KEY_SPACING, DEFAULT_SPACING)) }
    var marginCm by remember { mutableFloatStateOf(prefs.getFloat(KEY_MARGIN, DEFAULT_MARGIN_CM)) }
    var para by remember { mutableFloatStateOf(prefs.getFloat(KEY_PARA, DEFAULT_PARA)) }
    var showSettings by remember { mutableStateOf(false) }
    fun setSize(v: Float) { size = v.coerceIn(14f, 48f); prefs.edit().putFloat(KEY_SIZE, size).apply() }
    fun setMargin(v: Float) { marginCm = v.coerceIn(0f, 3f); prefs.edit().putFloat(KEY_MARGIN, marginCm).apply() }
    fun setPara(v: Float) { para = v.coerceIn(0f, 2f); prefs.edit().putFloat(KEY_PARA, para).apply() }
    fun setSpacing(v: Float) { spacing = v.coerceIn(0.95f, 2f); prefs.edit().putFloat(KEY_SPACING, spacing).apply() }

    // keep the screen on while reading at the grave
    val activity = ctx as? android.app.Activity
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Landscape: about a second after rotating, hide the app bar and system bars; a tap brings them back.
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var immersive by remember { mutableStateOf(false) }
    LaunchedEffect(landscape) {
        immersive = false
        if (landscape) { delay(1000); immersive = true }
    }
    val view = LocalView.current
    DisposableEffect(immersive) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (immersive) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    val paragraphs = remember(card.id, card.name, card.female) { model.prayer(card) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (!immersive) TopAppBar(
                title = { Text(card.name, style = MaterialTheme.typography.titleMedium, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, S.back) } },
                actions = {
                    TextButton(onClick = { setSize(size - 2f) }) { Text(S.smaller, fontSize = 20.sp) }
                    TextButton(onClick = { setSize(size + 2f) }) { Text(S.larger, fontSize = 20.sp) }
                    TextButton(onClick = { showSettings = true }) { Text(S.display, fontSize = 16.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { pad ->
        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false },
            confirmButton = {
                TextButton(onClick = { setSize(DEFAULT_SIZE); setSpacing(DEFAULT_SPACING); setMargin(DEFAULT_MARGIN_CM); setPara(DEFAULT_PARA) }) { Text(S.reset) }
                TextButton(onClick = { showSettings = false }) { Text(S.ok) }
            },
            title = { Text(S.display) },
            text = {
                Column {
                    Text(S.fontSize)
                    Slider(size, { setSize(it) }, valueRange = 14f..48f)
                    Text(S.lineSpacing)
                    Slider(spacing, { setSpacing(it) }, valueRange = 0.95f..2f)
                    Text("${S.paraSpacing}: ${"%.1f".format(para)}")
                    Slider(para, { setPara(it) }, valueRange = 0f..2f)
                    Text("${S.sideMargin}: ${"%.1f".format(marginCm)} ס״מ")
                    Slider(marginCm, { setMargin(it) }, valueRange = 0f..3f)
                }
            },
        )
        // Landscape: keep the text clear of the camera cut-out; the side margin (cm) is user-settable.
        val density = LocalDensity.current
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val cutout = WindowInsets.displayCutout
        val marginDp = if (landscape) (marginCm / 2.54f * 160f).dp else 14.dp
        val leftDp = maxOf(marginDp, with(density) { cutout.getLeft(density, LayoutDirection.Ltr).toDp() })
        val rightDp = maxOf(marginDp, with(density) { cutout.getRight(density, LayoutDirection.Ltr).toDp() })
        LazyColumn(
            Modifier.fillMaxSize().padding(pad)
                .pointerInput(Unit) { detectTapGestures { immersive = !immersive } }
                .pinchToZoom { setSize(size * it) },
            contentPadding = PaddingValues(
                start = if (rtl) rightDp else leftDp, end = if (rtl) leftDp else rightDp, top = 12.dp, bottom = 12.dp),
        ) {
            itemsIndexed(paragraphs) { _, p -> ParagraphView(p, size, spacing, para) }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
private fun ParagraphView(p: Paragraph, base: Float, spacing: Float, para: Float) {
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
    // gap between paragraphs, in units of the line height (headings get an extra half line above)
    val gap = (base * spacing * para).sp
    val extra = (base * spacing * 0.6f).sp
    val (align, top) = when (p.kind) {
        Kind.Title -> TextAlign.Center to 4.dp
        Kind.Heading -> TextAlign.Start to with(LocalDensity.current) { gap.toDp() + extra.toDp() }
        Kind.Body -> TextAlign.Justify to with(LocalDensity.current) { gap.toDp() }
    }
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(top = top),
        style = TextStyle(
            textAlign = align, textDirection = TextDirection.Rtl,
            lineHeight = (base * spacing).sp,
            lineBreak = if (p.kind == Kind.Body) LineBreak.Paragraph else LineBreak.Heading,
        ),
    )
}

/** Two-finger pinch changes the zoom; single-finger gestures are left alone so scrolling keeps working. */
private fun Modifier.pinchToZoom(onZoom: (Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size > 1) {
                val z = event.calculateZoom()
                if (z != 1f) onZoom(z)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}
