package com.github.musicyou.ui.screens.importplaylist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.musicyou.LocalPlayerPadding
import com.github.musicyou.R
import com.github.musicyou.utils.PlaylistImport
import com.github.musicyou.utils.toast
import kotlinx.coroutines.launch

private enum class ImportMode { Spotify, Text }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPlaylistScreen(
    pop: () -> Unit,
    onImported: (Long) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val resultTemplate = stringResource(R.string.import_playlist_result)
    val failedMessage = stringResource(R.string.import_playlist_failed)
    val scope = rememberCoroutineScope()
    val playerPadding = LocalPlayerPadding.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var mode by rememberSaveable { mutableStateOf(ImportMode.Spotify) }
    var spotifyUrl by rememberSaveable { mutableStateOf("") }
    var playlistName by rememberSaveable { mutableStateOf("") }
    var trackList by rememberSaveable { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }

    fun startImport() {
        if (isImporting) return
        isImporting = true
        progressText = null

        scope.launch {
            val source = when (mode) {
                ImportMode.Spotify -> PlaylistImport.Source.SpotifyUrl(spotifyUrl.trim())
                ImportMode.Text -> PlaylistImport.Source.TrackList(playlistName.trim(), trackList)
            }

            val result = PlaylistImport.import(source) { matched, total ->
                progressText = "$matched / $total"
            }

            isImporting = false
            result
                .onSuccess { importResult ->
                    context.toast(
                        String.format(
                            java.util.Locale.getDefault(),
                            resultTemplate,
                            importResult.matched,
                            importResult.total
                        )
                    )
                    onImported(importResult.playlistId)
                }
                .onFailure { error ->
                    progressText = null
                    context.toast(error.message ?: failedMessage)
                }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(id = R.string.import_playlist)) },
                navigationIcon = {
                    IconButton(onClick = pop) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp + playerPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.import_playlist_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { mode = ImportMode.Spotify },
                    enabled = !isImporting,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(id = R.string.import_from_spotify))
                }

                OutlinedButton(
                    onClick = { mode = ImportMode.Text },
                    enabled = !isImporting,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(id = R.string.import_from_list))
                }
            }

            if (mode == ImportMode.Spotify) {
                OutlinedTextField(
                    value = spotifyUrl,
                    onValueChange = { spotifyUrl = it },
                    label = { Text(text = stringResource(id = R.string.spotify_playlist_link)) },
                    placeholder = { Text(text = "https://open.spotify.com/playlist/…") },
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text(text = stringResource(id = R.string.playlist_name_hint)) },
                    singleLine = true,
                    enabled = !isImporting,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = trackList,
                    onValueChange = { trackList = it },
                    label = { Text(text = stringResource(id = R.string.import_from_list_hint)) },
                    enabled = !isImporting,
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(id = R.string.import_from_list_format),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = ::startImport,
                enabled = !isImporting && when (mode) {
                    ImportMode.Spotify -> spotifyUrl.isNotBlank()
                    ImportMode.Text -> trackList.isNotBlank()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(id = R.string.import_playlist))
            }

            if (isImporting) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = if (progressText != null) {
                            stringResource(id = R.string.import_progress, progressText ?: "")
                        } else {
                            stringResource(id = R.string.importing_playlist)
                        },
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }
}
