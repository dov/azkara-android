package com.dovgro.azkara.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.saveable.rememberSaveable
import com.dovgro.azkara.core.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dovgro.azkara.CardsModel
import com.dovgro.azkara.core.Card
import com.dovgro.azkara.core.HebrewFormat
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    model: CardsModel,
    snackbar: SnackbarHostState,
    onOpen: (Card) -> Unit,
    onEdit: (Card?) -> Unit,
    onShareCard: (Card) -> Unit,
    onSaveBackup: () -> Unit,
    onShareBackup: () -> Unit,
    onImport: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf<Card?>(null) }
    var confirmDelete by remember { mutableStateOf<Card?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val today = remember { LocalDate.now() }
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(S.appName, style = MaterialTheme.typography.titleLarge, fontSize = 40.sp) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(S.menuSave) }, onClick = { menu = false; onSaveBackup() })
                        DropdownMenuItem(text = { Text(S.menuShare) }, onClick = { menu = false; onShareBackup() })
                        DropdownMenuItem(text = { Text(S.menuImport) }, onClick = { menu = false; onImport() })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(S.menuAbout) }, onClick = { menu = false; about = true })
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEdit(null) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(S.add) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        if (about) AboutDialog { about = false }
        actions?.let { c ->
            AlertDialog(
                onDismissRequest = { actions = null },
                title = { Text(c.name, style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column {
                        TextButton({ actions = null; onEdit(c) }) { Text(S.editCard, fontSize = 18.sp) }
                        TextButton({ actions = null; onShareCard(c) }) { Text(S.shareCard, fontSize = 18.sp) }
                        TextButton({ actions = null; confirmDelete = c },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text(S.delete, fontSize = 18.sp)
                        }
                    }
                },
                confirmButton = { TextButton({ actions = null }) { Text(S.cancel) } },
            )
        }
        confirmDelete?.let { c ->
            AlertDialog(
                onDismissRequest = { confirmDelete = null },
                title = { Text(S.confirmDelete) }, text = { Text(c.name) },
                confirmButton = { TextButton({ model.delete(c.id); confirmDelete = null }) { Text(S.delete) } },
                dismissButton = { TextButton({ confirmDelete = null }) { Text(S.cancel) } },
            )
        }
        if (model.cards.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(pad).padding(32.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("✦", fontSize = 40.sp, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(12.dp))
                Text(S.emptyTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(S.emptyBody, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val shown = model.cards.filter { Search.matches(it.name, query) }
            Column(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text(S.search) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, S.clear) }
                    },
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FrankRuehl, fontSize = 20.sp,
                        textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
                )
                if (shown.isEmpty()) {
                    Text(S.noResults, Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(170.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shown, key = { it.id }) { c ->
                        CardTile(model, c, today, onOpen = { onOpen(c) }, onEdit = { onEdit(c) }, onLongPress = { actions = c })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardTile(model: CardsModel, c: Card, today: LocalDate, onOpen: () -> Unit, onEdit: () -> Unit, onLongPress: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.clip(shape).combinedClickable(onClick = onOpen, onLongClick = onLongPress),
    ) {
        Box {
            Portrait(c, model.photoFile(c.id), Modifier.fillMaxWidth().aspectRatio(0.9f))
            FilledTonalIconButton(
                onClick = onEdit,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(36.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
            ) { Icon(Icons.Default.Edit, S.edit, Modifier.size(18.dp)) }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                c.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontSize = 22.sp,
            )
            c.death?.let { h ->
                Spacer(Modifier.height(2.dp))
                Text(
                    (if (c.female) "נפטרה " else "נפטר ") + HebrewFormat.format(h),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                c.gregorian?.let {
                    Text(civilDate(it), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            yahrzeitLine(c, today)?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val version = remember {
        runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "${pi.versionName} (${S.build} ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(pi)})"
        }.getOrNull() ?: ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(S.ok) } },
        title = { Text("${S.appName} ${S.version} $version", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(S.aboutPurpose)
                Text(S.aboutNusach, fontWeight = FontWeight.Bold)
                Text(S.aboutHowTo)
                Text(S.aboutYahrzeit)
                HorizontalDivider()
                Text(S.author, fontWeight = FontWeight.Bold)
                Text("Dov Grobgeld", style = MaterialTheme.typography.bodyMedium)
                Text("dov.grobgeld@gmail.com", style = MaterialTheme.typography.bodyMedium)
                Text("© 2026", style = MaterialTheme.typography.bodyMedium)
                Text(S.aboutCredits, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
