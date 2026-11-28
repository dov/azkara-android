package com.dovgro.azkara.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/** Same proportions as the portrait on the cards (width / height). */
const val PORTRAIT_ASPECT = 0.9f

/**
 * Full-screen crop: the photo can be dragged and pinch-zoomed under a fixed portrait frame.
 * Returns the cropped bitmap (at source resolution; storage downsizes it).
 */
@Composable
fun CropDialog(source: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    val image = remember(source) { source.asImageBitmap() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(0f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    val pad = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }

    // the portrait frame, centred in the canvas
    fun frame(): Pair<Offset, Size> {
        val aw = size.width - 2 * pad; val ah = size.height - 2 * pad
        val fw = minOf(aw, ah * PORTRAIT_ASPECT); val fh = fw / PORTRAIT_ASPECT
        return Offset((size.width - fw) / 2, (size.height - fh) / 2) to Size(fw, fh)
    }
    fun minScale(): Float { val (_, f) = frame(); return maxOf(f.width / source.width, f.height / source.height) }
    fun clamp(s: Float, o: Offset): Offset {
        val (_, f) = frame()
        val mx = maxOf(0f, (source.width * s - f.width) / 2); val my = maxOf(0f, (source.height * s - f.height) / 2)
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }
    LaunchedEffect(size) { if (size != IntSize.Zero) { scale = minScale(); off = Offset.Zero } }

    fun crop(): Bitmap {
        val (fo, fs) = frame()
        val left = size.width / 2f - source.width * scale / 2f + off.x
        val top = size.height / 2f - source.height * scale / 2f + off.y
        val x = ((fo.x - left) / scale).roundToInt().coerceIn(0, source.width - 1)
        val y = ((fo.y - top) / scale).roundToInt().coerceIn(0, source.height - 1)
        val w = (fs.width / scale).roundToInt().coerceIn(1, source.width - x)
        val h = (fs.height / scale).roundToInt().coerceIn(1, source.height - y)
        return Bitmap.createBitmap(source, x, y, w, h)
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background0()) {
            Text(
                "${S.cropTitle} · ${S.cropHint}", color = Color.White,
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
            )
            Canvas(
                Modifier.weight(1f).fillMaxWidth().onSizeChanged { size = it }
                    .pointerInput(source) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (scale == 0f) return@detectTransformGestures
                            val s = (scale * zoom).coerceIn(minScale(), minScale() * 8f)
                            scale = s
                            off = clamp(s, off + pan)
                        }
                    }
            ) {
                if (scale == 0f) return@Canvas
                val iw = source.width * scale; val ih = source.height * scale
                drawImage(
                    image,
                    dstOffset = IntOffset((size.width / 2f - iw / 2 + off.x).roundToInt(), (size.height / 2f - ih / 2 + off.y).roundToInt()),
                    dstSize = IntSize(iw.roundToInt(), ih.roundToInt()),
                )
                val (fo, fs) = frame()
                val dim = Color(0xB3000000)
                drawRect(dim, Offset.Zero, Size(size.width.toFloat(), fo.y))
                drawRect(dim, Offset(0f, fo.y + fs.height), Size(size.width.toFloat(), size.height - fo.y - fs.height))
                drawRect(dim, Offset(0f, fo.y), Size(fo.x, fs.height))
                drawRect(dim, Offset(fo.x + fs.width, fo.y), Size(size.width - fo.x - fs.width, fs.height))
                drawRect(Color.White, fo, fs, style = Stroke(2.dp.toPx()))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel) { Text(S.cancel, color = Color.White) }
                Button(onClick = { onDone(crop()) }) { Text(S.ok) }
            }
        }
    }
}

private fun Modifier.background0(): Modifier = this.then(Modifier.background(Color.Black))
