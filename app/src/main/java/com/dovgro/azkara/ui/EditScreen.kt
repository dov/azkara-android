package com.dovgro.azkara.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.dovgro.azkara.CardsModel
import com.dovgro.azkara.core.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(model: CardsModel, existing: Card?, onDone: () -> Unit) {
    val today = remember { LocalDate.now() }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var female by rememberSaveable { mutableStateOf(existing?.female ?: false) }

    // --- date: either civil (+ after sunset) or Hebrew
    var hebrewMode by rememberSaveable { mutableStateOf(existing != null && existing.gregorian == null && existing.death != null) }
    var greg by rememberSaveable { mutableStateOf(existing?.gregorian?.toString()) }
    var afterSunset by rememberSaveable { mutableStateOf(existing?.afterSunset ?: false) }
    val h0 = existing?.death ?: HebrewCalendar.fromGregorian(today)
    var hDay by rememberSaveable { mutableStateOf(if (existing?.death != null) h0.day.toString() else "") }
    var hMonth by rememberSaveable { mutableIntStateOf(h0.month) }
    var hYear by rememberSaveable { mutableStateOf(h0.year.toString()) }

    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    val scope = rememberCoroutineScope()
    var removePhoto by rememberSaveable { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) scope.launch { cropSource = withContext(Dispatchers.IO) { model.decodePhoto(it) } }
    }

    // --- derived dates
    val gregDate = greg?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val hebrewEntered: HDate? = if (hebrewMode) {
        val y = hYear.toIntOrNull(); val d = hDay.toIntOrNull()
        if (y != null && d != null && y in 3000..9999) HDate(y, hMonth, d).takeIf { DeathDates.isValid(it) } else null
    } else null
    val death: HDate? = if (hebrewMode) hebrewEntered else gregDate?.let { DeathDates.hebrewFor(it, afterSunset) }
    val gregOut: LocalDate? = if (hebrewMode) hebrewEntered?.let { HebrewCalendar.toGregorian(it) } else gregDate

    fun save() {
        if (name.isBlank()) { nameError = true; return }
        val base = existing ?: Card(name = "", female = female)
        val card = base.copy(
            name = name.trim(), female = female,
            death = death, gregorian = gregOut, afterSunset = !hebrewMode && afterSunset,
        )
        model.upsert(card, photo, removePhoto)
        onDone()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) S.add else S.edit, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, S.cancel) } },
                actions = {
                    if (existing != null) IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, S.delete, tint = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { save() }) { Text(S.save, fontSize = 18.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // photo
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val ph = Modifier.size(112.dp).clip(RoundedCornerShape(16.dp)).clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                when {
                    photo != null -> Image(photo!!.asImageBitmap(), null, ph, contentScale = ContentScale.Crop)
                    existing != null && existing.hasPhoto && !removePhoto -> Portrait(existing, model.photoFile(existing.id), ph)
                    else -> Monogram(name, ph)
                }
                Column {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(S.pickPhoto) }
                    if (photo != null || (existing?.hasPhoto == true && !removePhoto))
                        TextButton(onClick = { photo = null; removePhoto = existing?.hasPhoto == true }) { Text(S.removePhoto) }
                }
            }

            OutlinedTextField(
                value = name, onValueChange = { name = it; nameError = false },
                label = { Text(S.name) }, isError = nameError,
                supportingText = { Text(if (nameError) S.nameRequired else S.nameHint) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontFamily = FrankRuehl, fontSize = 24.sp, fontWeight = FontWeight.Bold, textDirection = TextDirection.Rtl),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = !female, onClick = { female = false }, label = { Text(S.male, fontSize = 16.sp) })
                FilterChip(selected = female, onClick = { female = true }, label = { Text(S.female, fontSize = 16.sp) })
            }

            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = !hebrewMode, onClick = {
                    // carry the date already entered over to the civil fields
                    if (hebrewMode) { gregOut?.let { greg = it.toString(); afterSunset = false }; hebrewMode = false }
                }, label = { Text(S.gregorianDate) })
                FilterChip(selected = hebrewMode, onClick = {
                    // carry the date already entered over to the Hebrew fields
                    if (!hebrewMode) { death?.let { hDay = it.day.toString(); hMonth = it.month; hYear = it.year.toString() }; hebrewMode = true }
                }, label = { Text(S.hebrewDate) })
            }

            if (!hebrewMode) {
                OutlinedButton(onClick = { showPicker = true }) {
                    Text(gregDate?.let { civilDate(it) } ?: S.pickDate, fontSize = 18.sp)
                }
                Row(Modifier.fillMaxWidth().clickable { afterSunset = !afterSunset }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(afterSunset, { afterSunset = it })
                    Text(S.afterSunset, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    OutlinedTextField(
                        hDay, { hDay = it.filter(Char::isDigit).take(2) }, label = { Text(S.day) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        hYear, { hYear = it.filter(Char::isDigit).take(4) }, label = { Text(S.year) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.3f),
                    )
                }
                val yr = hYear.toIntOrNull()?.takeIf { it in 3000..9999 } ?: h0.year
                val months = HebrewCalendar.monthsInOrder(yr)
                if (hMonth !in months) hMonth = HebrewCalendar.ADAR
                var monthMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { monthMenu = true }) {
                        Text("${S.month}: ${HebrewFormat.monthName(yr, hMonth)}", fontSize = 18.sp)
                    }
                    DropdownMenu(monthMenu, { monthMenu = false }) {
                        months.forEach { m ->
                            DropdownMenuItem(text = { Text(HebrewFormat.monthName(yr, m)) }, onClick = { hMonth = m; monthMenu = false })
                        }
                    }
                }
            }

            // live preview of the converted date and the next yahrzeit
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    if (death != null && gregOut != null) {
                        Text(HebrewFormat.format(death), style = MaterialTheme.typography.titleMedium)
                        Text(civilDate(gregOut), style = MaterialTheme.typography.bodyMedium)
                        val tmp = Card(name = name, female = female, death = death)
                        yahrzeitLine(tmp, today)?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    } else {
                        Text("—", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            if (existing != null) {
                TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(S.delete)
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    cropSource?.let { src ->
        CropDialog(src, onCancel = { cropSource = null }, onDone = { photo = it; removePhoto = false; cropSource = null })
    }
    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (gregDate ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { greg = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    showPicker = false
                }) { Text(S.ok) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(S.cancel) } },
        ) { DatePicker(state) }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(S.confirmDelete) },
            text = { Text(existing.name) },
            confirmButton = { TextButton(onClick = { model.delete(existing.id); onDone() }) { Text(S.delete) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(S.cancel) } },
        )
    }
}
