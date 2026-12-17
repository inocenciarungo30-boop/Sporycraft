package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogleAccount
import com.example.model.AudioTrack
import com.example.model.PublishedTrack
import com.example.model.SourceType
import com.example.ui.components.SonoraArtwork
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorderSoft
import com.example.ui.theme.SpotyHeartCoral
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotySurfaceHigh
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private val publishGenres = listOf(
    "Pop", "Eletrônica", "Hip-Hop", "Lo-Fi", "Rock", "R&B", "Sertanejo", "Funk", "MPB"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PublishTrackSheet(
    currentUser: FirebaseUser?,
    myPublishedTracks: List<PublishedTrack>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onExtractLocalMetadata: suspend (Uri) -> AudioTrack?,
    onPreviewStreamUrl: (AudioTrack) -> Unit,
    onPublish: (
        editingTrackId: String?,
        title: String,
        artistName: String,
        album: String,
        genre: String,
        description: String,
        audioUrl: String,
        coverUrl: String,
        durationMs: Long
    ) -> Unit,
    onDeletePublished: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var artistName by remember(currentUser?.displayName) {
        mutableStateOf(currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "")
    }
    var album by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("Pop") }
    var description by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var durationMs by remember { mutableLongStateOf(180_000L) }
    var trackToDelete by remember { mutableStateOf<PublishedTrack?>(null) }

    val audioMetadataPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val meta = onExtractLocalMetadata(uri)
                if (meta != null) {
                    if (title.isBlank()) title = meta.title
                    if (artistName.isBlank() && meta.artist != "Arquivo do Dispositivo") {
                        artistName = meta.artist
                    }
                    if (album.isBlank() && meta.album != "Local") album = meta.album
                    if (meta.durationMs > 0L) durationMs = meta.durationMs
                }
            }
        }
    }

    trackToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            containerColor = SpotySurfaceContainer,
            title = { Text("Remover música pública?") },
            text = {
                Text("\"${target.title}\" será removida do catálogo público da comunidade Spotycraft.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePublished(target.id)
                        if (editingId == target.id) {
                            editingId = null
                            title = ""
                            audioUrl = ""
                            coverUrl = ""
                            description = ""
                        }
                        trackToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotyHeartCoral,
                        contentColor = SpotyOnBrand
                    )
                ) {
                    Text(stringResource(R.string.action_delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val audioUrlValid = audioUrl.trim().matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))
    val coverUrlValid = coverUrl.trim().isEmpty() ||
        coverUrl.trim().matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(SpotyBrandGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = SpotyOnBrand
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingId != null) {
                            "Editar Música Publicada"
                        } else {
                            stringResource(R.string.publish_studio_title)
                        },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.publish_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Inline Creator Authentication Card (No cold-start login gate)
            Surface(
                color = SpotySurfaceHigh,
                border = BorderStroke(
                    1.dp,
                    if (currentUser != null) SpotyOrange.copy(alpha = 0.45f) else SpotyGlassBorderSoft
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (currentUser == null) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = SpotyAmber,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Conecte sua conta Google para publicar",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Ouvir músicas é livre para todos. Para publicar e gerenciar suas faixas públicas, entre com 1 toque.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (authError != null) {
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SpotyHeartCoral
                            )
                        }
                        Button(
                            onClick = {
                                authError = null
                                authLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { authLoading = false },
                                    onAuthError = { msg ->
                                        authLoading = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { authLoading = false }
                                )
                            },
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotyOrange,
                                contentColor = SpotyOnBrand
                            ),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("publish_google_signin_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = SpotyOnBrand,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Entrar com Google", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = SpotyAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser.displayName ?: currentUser.email ?: "Criador Conectado",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pronto para publicar para todo o público",
                                style = MaterialTheme.typography.labelSmall,
                                color = SpotyAmber
                            )
                        }
                        TextButton(
                            onClick = {
                                signOutGoogleAccount(credentialManager, scope)
                            }
                        ) {
                            Text("Sair", color = SpotyHeartCoral)
                        }
                    }
                }
            }

            if (currentUser != null) {
                // Quick metadata auto-fill from local MP3/M4A file
                OutlinedButton(
                    onClick = { audioMetadataPicker.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = SpotyAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preencher título/artista de um arquivo MP3 local")
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 200) title = it },
                    label = { Text("Título da música *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_title_input")
                )

                OutlinedTextField(
                    value = artistName,
                    onValueChange = { if (it.length <= 150) artistName = it },
                    label = { Text("Artista / Nome artístico *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_artist_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = album,
                        onValueChange = { if (it.length <= 150) album = it },
                        label = { Text("Álbum / EP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    val durMinutes = (durationMs / 1000L).toInt()
                    OutlinedTextField(
                        value = durMinutes.toString(),
                        onValueChange = { raw ->
                            val secs = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                            durationMs = (secs * 1000L).coerceIn(0L, 86_400_000L)
                        },
                        label = { Text("Duração (s)") },
                        singleLine = true,
                        modifier = Modifier.width(120.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Estilo musical",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        publishGenres.forEach { genre ->
                            FilterChip(
                                selected = selectedGenre == genre,
                                onClick = { selectedGenre = genre },
                                label = { Text(genre) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SpotyOrange,
                                    selectedLabelColor = SpotyOnBrand,
                                    containerColor = SpotySurfaceHigh
                                ),
                                border = null
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = audioUrl,
                    onValueChange = { if (it.length <= 1000) audioUrl = it },
                    label = { Text("Link direto do áudio (https://... .mp3/.m4a) *") },
                    supportingText = {
                        Text("Cole a URL pública do áudio para que todos possam reproduzir em streaming.")
                    },
                    isError = audioUrl.isNotBlank() && !audioUrlValid,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_audio_url_input")
                )

                if (audioUrlValid) {
                    OutlinedButton(
                        onClick = {
                            onPreviewStreamUrl(
                                AudioTrack(
                                    id = "preview_${audioUrl.hashCode()}",
                                    title = title.ifBlank { "Prévia da Publicação" },
                                    artist = artistName.ifBlank { "Criador" },
                                    album = album,
                                    artworkUrl = coverUrl.trim(),
                                    audioUrl = audioUrl.trim(),
                                    durationMs = durationMs,
                                    sourceType = SourceType.COMMUNITY,
                                    genre = selectedGenre
                                )
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SpotyAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = SpotyAmber
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Testar reprodução do áudio agora", color = SpotyAmber)
                    }
                }

                OutlinedTextField(
                    value = coverUrl,
                    onValueChange = { if (it.length <= 600) coverUrl = it },
                    label = { Text("URL da capa (https://..., opcional)") },
                    isError = !coverUrlValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 400) description = it },
                    label = { Text("Sobre a música (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editingId != null) {
                        OutlinedButton(
                            onClick = {
                                editingId = null
                                title = ""
                                album = ""
                                description = ""
                                audioUrl = ""
                                coverUrl = ""
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }

                    Button(
                        onClick = {
                            onPublish(
                                editingId,
                                title.trim(),
                                artistName.trim(),
                                album.trim(),
                                selectedGenre,
                                description.trim(),
                                audioUrl.trim(),
                                coverUrl.trim(),
                                durationMs
                            )
                            editingId = null
                            title = ""
                            album = ""
                            description = ""
                            audioUrl = ""
                            coverUrl = ""
                        },
                        enabled = !isSubmitting &&
                            title.trim().isNotEmpty() &&
                            artistName.trim().isNotEmpty() &&
                            audioUrlValid &&
                            coverUrlValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpotyOrange,
                            contentColor = SpotyOnBrand
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("publish_submit_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = SpotyOnBrand,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (editingId != null) "Salvar alterações" else "Publicar para o público",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (myPublishedTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Suas Músicas Publicadas (${myPublishedTracks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SpotyAmber
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    myPublishedTracks.forEach { pub ->
                        Surface(
                            color = SpotySurfaceHigh,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SpotyGlassBorderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPreviewStreamUrl(pub.toAudioTrack()) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SonoraArtwork(
                                    artworkUrl = pub.coverUrl,
                                    contentDescription = pub.title,
                                    modifier = Modifier.size(48.dp),
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pub.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pub.artistName} • ${pub.genre} • ${pub.playsCount} plays",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingId = pub.id
                                        title = pub.title
                                        artistName = pub.artistName
                                        album = pub.album
                                        selectedGenre = pub.genre
                                        description = pub.description
                                        audioUrl = pub.audioUrl
                                        coverUrl = pub.coverUrl
                                        durationMs = pub.durationMs
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.action_rename),
                                        tint = SpotyAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { trackToDelete = pub }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = SpotyHeartCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
