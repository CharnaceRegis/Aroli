package com.aroli.storybox.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aroli.storybox.data.WifiController
import com.aroli.storybox.data.WifiNetwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Choix du réseau Wi-Fi sans sortir du kiosque : aucune fenêtre système. */
@Composable
fun WifiDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val wifi = remember { WifiController(context) }
    if (!wifi.isDeviceOwner) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Wi-Fi") },
            text = { Text("Le Wi-Fi se choisit ici seulement en mode kiosque. Sinon, passez par les réglages du téléphone.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
        )
        return
    }

    val scope = rememberCoroutineScope()
    var networks by remember { mutableStateOf(emptyList<WifiNetwork>()) }
    var asking by remember { mutableStateOf<WifiNetwork?>(null) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var connecting by remember { mutableStateOf(false) }

    DisposableEffect(wifi) {
        wifi.open()
        onDispose { wifi.close() }
    }
    LaunchedEffect(wifi) {
        while (true) {
            networks = wifi.scan()
            delay(3_000)
        }
    }

    fun connect(network: WifiNetwork, key: String?) {
        scope.launch {
            connecting = true
            message = "Connexion à ${network.ssid}…"
            if (wifi.connect(network, key)) {
                message = "Connecté à ${network.ssid}"
                asking = null
            } else {
                message = "Connexion impossible. Vérifiez le mot de passe."
                if (network.secured) asking = network
            }
            password = ""
            connecting = false
        }
    }

    val target = asking
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(target?.ssid ?: "Wi-Fi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                message?.let { Text(it) }
                if (target != null) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(64) },
                        label = { Text("Mot de passe") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                    )
                } else {
                    if (networks.isEmpty()) Text("Recherche des réseaux…")
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(networks) { network ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !connecting) {
                                        when {
                                            wifi.isConnectedTo(network) -> message = "Déjà connecté à ${network.ssid}"
                                            !network.secured || wifi.isSaved(network) -> connect(network, null)
                                            else -> {
                                                message = null
                                                asking = network
                                            }
                                        }
                                    }
                                    .heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(network.ssid, style = MaterialTheme.typography.bodyMedium)
                                if (network.secured) Icon(Icons.Default.Lock, contentDescription = "Protégé")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (target != null) {
                TextButton(
                    onClick = { connect(target, password) },
                    enabled = !connecting && password.length >= 8,
                ) { Text("Se connecter") }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (target != null && !connecting) {
                    asking = null
                    password = ""
                    message = null
                } else {
                    onDismiss()
                }
            }) { Text(if (target != null && !connecting) "Retour" else "Fermer") }
        },
    )
}
