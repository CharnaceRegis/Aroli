package com.aroli.storybox

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.player.PlayerViewModel
import com.aroli.storybox.ui.AroliTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// Le sélecteur s'ouvre sur Documents : le parent y choisit n'importe quel dossier (Documents lui-même convient).
private val DOCUMENTS_URI: Uri =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

/** Point d'entrée Android. L'écran affiché se décide dans [AroliApp]. */
class MainActivity : ComponentActivity() {

    private val playerViewModel: PlayerViewModel by viewModels()
    private val libraryViewModel: LibraryViewModel by viewModels()
    private lateinit var appSettings: AppSettings

    private val pickFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            // Écriture : les livres empruntés à la bibliothèque s'écrivent dans ce dossier.
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            lifecycleScope.launch {
                appSettings.setFolderUri(uri.toString())
                appSettings.setMode(ContentMode.LOCAL)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appSettings = AppSettings(applicationContext)

        // Preload all initial settings synchronously to avoid "No stories" flicker on startup
        val initialSettings = runBlocking { appSettings.readInitialSettings() }

        // Kid-facing kiosk screen: ignore system back gesture (Phase 5 adds screen pinning on top of this).
        onBackPressedDispatcher.addCallback(this) { /* no-op */ }
        setContent {
            AroliTheme {
                AroliApp(
                    activity = this@MainActivity,
                    appSettings = appSettings,
                    initialSettings = initialSettings,
                    playerViewModel = playerViewModel,
                    libraryViewModel = libraryViewModel,
                    onPickFolder = { pickFolderLauncher.launch(DOCUMENTS_URI) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        pinKiosk()
    }

    // Barre de navigation masquée, réappliqué à chaque retour de focus (dialogue, clavier) ;
    // un balayage depuis le bord la montre un court instant.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}
