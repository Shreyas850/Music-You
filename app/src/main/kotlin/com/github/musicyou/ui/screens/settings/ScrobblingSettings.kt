package com.github.musicyou.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.musicyou.R
import com.github.musicyou.utils.ProviderLastFm
import com.github.musicyou.utils.ProviderListenBrainz
import com.github.musicyou.utils.Scrobbling
import com.github.musicyou.utils.preferences
import com.github.musicyou.utils.scrobbleEnabledKey
import com.github.musicyou.utils.scrobbleLastFmApiKeyKey
import com.github.musicyou.utils.scrobbleLastFmApiSecretKey
import com.github.musicyou.utils.scrobbleLastFmSessionKey
import com.github.musicyou.utils.scrobbleProviderKey
import com.github.musicyou.utils.scrobbleTokenKey
import com.github.musicyou.utils.toast
import com.github.scrobbler.LastFmScrobbler
import com.github.scrobbler.ListenBrainzScrobbler
import kotlinx.coroutines.launch

@Composable
fun ScrobblingDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val connectedMessage = stringResource(R.string.scrobbling_connected)
    val failedMessage = stringResource(R.string.scrobbling_failed)
    val scope = rememberCoroutineScope()
    val preferences = context.preferences

    var provider by remember {
        mutableStateOf(preferences.getString(scrobbleProviderKey, ProviderListenBrainz) ?: ProviderListenBrainz)
    }
    var token by remember { mutableStateOf(preferences.getString(scrobbleTokenKey, null).orEmpty()) }
    var apiKey by remember { mutableStateOf(preferences.getString(scrobbleLastFmApiKeyKey, null).orEmpty()) }
    var apiSecret by remember { mutableStateOf(preferences.getString(scrobbleLastFmApiSecretKey, null).orEmpty()) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isTesting by remember { mutableStateOf(false) }

    fun save() {
        preferences.edit()
            .putString(scrobbleProviderKey, provider)
            .putString(scrobbleTokenKey, token.takeIf { it.isNotBlank() })
            .putString(scrobbleLastFmApiKeyKey, apiKey.takeIf { it.isNotBlank() })
            .putString(scrobbleLastFmApiSecretKey, apiSecret.takeIf { it.isNotBlank() })
            .apply()
    }

    fun verify() {
        if (isTesting) return
        isTesting = true
        scope.launch {
            save()

            val result: Result<Unit> = when (provider) {
                ProviderLastFm -> {
                    val storedSessionKey = preferences.getString(scrobbleLastFmSessionKey, null)
                    when {
                        apiKey.isNotBlank() && apiSecret.isNotBlank() &&
                                username.isNotBlank() && password.isNotBlank() -> {
                            LastFmScrobbler(apiKey, apiSecret)
                                .authenticate(username, password)
                                .mapCatching { sessionKey ->
                                    preferences.edit()
                                        .putString(scrobbleLastFmSessionKey, sessionKey)
                                        .apply()
                                }
                                .map { }
                        }

                        !storedSessionKey.isNullOrBlank() -> {
                            LastFmScrobbler(apiKey, apiSecret, storedSessionKey).test()
                        }

                        else -> Result.failure(
                            IllegalStateException("Enter username, password, API key and secret")
                        )
                    }
                }

                else -> if (token.isNotBlank()) {
                    ListenBrainzScrobbler(token).test()
                } else {
                    Result.failure(IllegalStateException("Enter your ListenBrainz token"))
                }
            }

            // Only enable scrobbling once the credentials have actually been accepted. The old
            // flow enabled it before verifying and dismissed the dialog immediately, so a failed
            // verification silently left scrobbling switched on with broken credentials.
            result.fold(
                onSuccess = {
                    preferences.edit().putBoolean(scrobbleEnabledKey, true).apply()
                    context.toast(connectedMessage)
                    onDismiss()
                },
                onFailure = {
                    preferences.edit().putBoolean(scrobbleEnabledKey, false).apply()
                    context.toast(it.message ?: failedMessage)
                }
            )
            isTesting = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(id = R.string.scrobbling)) },
        confirmButton = {
            TextButton(
                onClick = { verify() },
                enabled = !isTesting
            ) {
                Text(text = stringResource(id = R.string.save_and_verify))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                preferences.edit().putBoolean(scrobbleEnabledKey, false).apply()
                onDismiss()
            }) {
                Text(text = stringResource(id = R.string.turn_off))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(id = R.string.scrobbling_description),
                    style = MaterialTheme.typography.bodySmall
                )

                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null
                    )

                    FilterChip(
                        selected = provider == ProviderListenBrainz,
                        onClick = { provider = ProviderListenBrainz },
                        label = { Text(text = "ListenBrainz") }
                    )

                    FilterChip(
                        selected = provider == ProviderLastFm,
                        onClick = { provider = ProviderLastFm },
                        label = { Text(text = "Last.fm") }
                    )
                }

                if (provider == ProviderLastFm) {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(text = "Last.fm API key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiSecret,
                        onValueChange = { apiSecret = it },
                        label = { Text(text = "Last.fm API secret") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(text = stringResource(id = R.string.username)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(text = stringResource(id = R.string.password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text(text = "ListenBrainz user token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    )
}
