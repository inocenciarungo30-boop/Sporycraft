package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.remote.signOutGoogleAccount
import com.example.model.UserProfile
import com.example.player.PlayerUiState
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyHeartCoral
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotySurfaceHigh
import com.google.firebase.auth.FirebaseUser

private val preferredGenreOptions = listOf(
    "Tudo" to "Tudo",
    "Electronic" to "Eletrônica",
    "Hip-Hop/Rap" to "Hip-Hop",
    "Lo-Fi" to "Lo-Fi",
    "Rock" to "Rock",
    "R&B/Soul" to "R&B"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSyncSheet(
    userProfile: UserProfile?,
    playerState: PlayerUiState,
    currentUser: FirebaseUser? = null,
    onDismiss: () -> Unit,
    onSavePreferences: (displayName: String, preferredGenre: String) -> Unit,
    onOpenPublishStudio: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName?.ifBlank { null } ?: "Ouvinte Spotycraft")
    }
    var selectedGenre by remember(userProfile?.preferredGenre) {
        mutableStateOf(userProfile?.preferredGenre?.ifBlank { "Tudo" } ?: "Tudo")
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineSmall
            )

            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SpotyOrange.copy(alpha = 0.22f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = displayName.firstOrNull()?.uppercase() ?: "S",
                                style = MaterialTheme.typography.headlineSmall,
                                color = SpotyAmber
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.profile_sync_badge),
                            style = MaterialTheme.typography.bodySmall,
                            color = SpotyAmber
                        )
                    }
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                label = { Text(stringResource(R.string.profile_display_name)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.profile_fav_genre),
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    preferredGenreOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = selectedGenre == id,
                            onClick = { selectedGenre = id },
                            label = { Text(label) },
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

            Surface(
                color = SpotySurfaceHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = SpotyAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.profile_synced_audio),
                            style = MaterialTheme.typography.labelLarge,
                            color = SpotyAmber
                        )
                        Text(
                            text = "Equalizador: ${playerState.eqPreset.displayName} • Graves: ${playerState.bassBoostStrength / 10}% • ${playerState.playbackSpeed}x • Crossfade: ${playerState.crossfadeSeconds}s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenPublishStudio()
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = SpotyAmber, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_publish_music), color = SpotyAmber)
            }

            if (currentUser != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Criador Google: ${currentUser.email ?: currentUser.displayName ?: currentUser.uid}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { signOutGoogleAccount(credentialManager, scope) }
                    ) {
                        Text("Desconectar", color = SpotyHeartCoral)
                    }
                }
            }

            Button(
                onClick = {
                    onSavePreferences(displayName.trim(), selectedGenre)
                    onDismiss()
                },
                enabled = displayName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpotyOrange,
                    contentColor = SpotyOnBrand
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_save),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
