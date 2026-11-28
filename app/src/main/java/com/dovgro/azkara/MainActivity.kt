package com.dovgro.azkara

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.FileProvider
import com.dovgro.azkara.core.Card
import com.dovgro.azkara.data.Reminders
import com.dovgro.azkara.ui.*
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: CardsModel by viewModels()

    /** A backup/card zip handed to us by another app (tap on a received file, or "share to"). */
    private var incoming by mutableStateOf<Uri?>(null)

    private fun handleIntent(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND ->
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) incoming = uri
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        Reminders.ensureChannel(this)
        Reminders.schedule(this)
        setContent {
            AzkaraTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        // the logo as a faint watermark behind every screen: full height in portrait
                        // (the square logo is cropped at the sides), whole logo in landscape
                        val portrait = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
                        Image(
                            painterResource(R.drawable.ic_launcher_foreground), null,
                            Modifier.fillMaxSize().padding(if (portrait) 0.dp else 24.dp).alpha(0.15f),
                            contentScale = if (portrait) ContentScale.FillHeight else ContentScale.Fit,
                        )
                        App()
                    }
                }
            }
        }
    }

    @Composable
    private fun App() {
        // screen: "home" | "prayer:<id>" | "edit:<id>" | "new"
        var screen by rememberSaveable { mutableStateOf("home") }
        val snackbar = remember { SnackbarHostState() }
        var message by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); message = null } }

        val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                message = runCatching {
                    contentResolver.openOutputStream(uri)!!.use { model.export(it) }
                    S.saveDone
                }.getOrElse { S.importFailed }
            }
        }
        val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                message = runCatching {
                    val r = contentResolver.openInputStream(uri)!!.use { model.import(it) }
                    "${S.importDone}: ${r.added} חדשים, ${r.updated} עודכנו"
                }.getOrElse { S.importFailed }
            }
        }

        LaunchedEffect(incoming) {
            incoming?.let { uri ->
                message = runCatching {
                    val r = contentResolver.openInputStream(uri)!!.use { model.import(it) }
                    "${S.importDone}: ${r.added} חדשים, ${r.updated} עודכנו"
                }.getOrElse { S.importFailed }
                incoming = null
                screen = "home"
            }
        }

        fun shareCard(c: Card) {
            val dir = File(cacheDir, "exports").also { it.mkdirs() }
            val f = File(dir, "azkara-card-${c.id.take(8)}.zip")
            f.outputStream().use { model.export(it, listOf(c)) }
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("application/zip")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
        }

        fun backupName() = "azkara-backup-${LocalDate.now()}.zip"
        fun shareBackup() {
            if (model.cards.isEmpty()) { message = S.nothingToExport; return }
            val dir = File(cacheDir, "exports").also { it.mkdirs() }
            val f = File(dir, backupName())
            f.outputStream().use { model.export(it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("application/zip")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
        }

        BackHandler(enabled = screen != "home") { screen = "home" }

        when {
            screen == "home" -> HomeScreen(
                model, snackbar,
                onOpen = { screen = "prayer:${it.id}" },
                onEdit = { screen = if (it == null) "new" else "edit:${it.id}" },
                onShareCard = ::shareCard,
                onSaveBackup = {
                    if (model.cards.isEmpty()) message = S.nothingToExport else createDoc.launch(backupName())
                },
                onShareBackup = ::shareBackup,
                onImport = { openDoc.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            )
            screen.startsWith("prayer:") -> {
                val c = model.card(screen.removePrefix("prayer:"))
                if (c == null) screen = "home" else PrayerScreen(model, c) { screen = "home" }
            }
            screen == "new" -> EditScreen(model, null) { screen = "home" }
            screen.startsWith("edit:") -> {
                val c = model.card(screen.removePrefix("edit:"))
                if (c == null) screen = "home" else EditScreen(model, c) { screen = "home" }
            }
        }
    }
}
