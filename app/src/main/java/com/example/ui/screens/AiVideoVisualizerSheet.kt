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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AudioTrack
import com.example.ui.theme.SpotyAmber
import com.example.ui.theme.SpotyBrandGradient
import com.example.ui.theme.SpotyGlassBorder
import com.example.ui.theme.SpotyOnBrand
import com.example.ui.theme.SpotyOrange
import com.example.ui.theme.SpotySurfaceContainer
import com.example.ui.theme.SpotySurfaceHigh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiVideoVisualizerSheet(
    activeTrack: AudioTrack?,
    onDismiss: () -> Unit,
    onGenerateAiVideoScript: (String, Uri?, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var prompt by remember { mutableStateOf(activeTrack?.let { "Create a cinematic 16:9 music video storyboard and visualizer prompt for '${it.title}' by ${it.artist}" } ?: "Create a futuristic 16:9 neon synthwave music video animation concept") }
    var aspectRatio by remember { mutableStateOf("16:9") }
    var isGenerating by remember { mutableStateOf(false) }
    var generatedResult by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SpotySurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(SpotyBrandGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = SpotyOnBrand, modifier = Modifier.size(24.dp))
                }
                Column {
                    Text(
                        text = "Spotycraft AI Video Visualizer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Animate images into video using Gemini AI (16:9 & 9:16)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = SpotySurfaceHigh,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SpotyGlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                imagePickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedImageUri != null) {
                                AsyncImage(
                                    model = selectedImageUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = SpotyAmber, modifier = Modifier.size(32.dp))
                                    Text("Toque para escolher uma foto/capa", style = MaterialTheme.typography.bodyMedium, color = SpotyAmber)
                                    Text("Formato suportado para animação em vídeo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Prompt para o Vídeo / Visualizador") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { aspectRatio = "16:9" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (aspectRatio == "16:9") SpotyOrange else SpotySurfaceHigh
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("16:9 (Paisagem)")
                        }
                        Button(
                            onClick = { aspectRatio = "9:16" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (aspectRatio == "9:16") SpotyOrange else SpotySurfaceHigh
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("9:16 (Retrato)")
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            isGenerating = true
                            onGenerateAiVideoScript(prompt, selectedImageUri) { result ->
                                generatedResult = result
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating && prompt.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpotyOrange,
                            contentColor = SpotyOnBrand
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = SpotyOnBrand)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gerar Vídeo & Visualizador com IA", fontWeight = FontWeight.Bold)
                    }
                }

                if (generatedResult != null) {
                    item {
                        Surface(
                            color = SpotySurfaceHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Resultado do Visualizador de Vídeo ($aspectRatio):", style = MaterialTheme.typography.titleSmall, color = SpotyAmber)
                                Text(generatedResult.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
