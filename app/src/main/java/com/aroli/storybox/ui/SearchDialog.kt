package com.aroli.storybox.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization

/** L'enfant tape au clavier ; la touche « loupe » du clavier lance la recherche. */
@Composable
internal fun SearchDialog(onSearch: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    // Le clavier sort tout seul, sans toucher le champ.
    LaunchedEffect(Unit) { focus.requestFocus() }
    val submit = { if (query.isNotBlank()) onSearch(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Que cherches-tu ?") },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = submit, enabled = query.isNotBlank()) { Text("Chercher") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}
