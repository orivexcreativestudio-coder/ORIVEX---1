package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import com.example.ProviderHealthState
import com.example.core.HardwareDetector
import com.example.core.HardwareReport
import com.example.core.StudioPreferences
import com.example.media.providers.ProviderRegistry
import com.example.media.providers.SelfHostedOpenSourceProvider
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.AiViolet
import com.example.ui.theme.AiVioletContainer
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldContainer
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface

@Composable
fun SettingsScreen(
    preferences: StudioPreferences,
    hardware: HardwareReport,
    installedTtsLanguages: List<String>,
    storageUsageBytes: Long,
    providerHealth: ProviderHealthState,
    onBack: () -> Unit,
    onToggleLowResource: (Boolean) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onToggleDucking: (Boolean) -> Unit,
    onServerUrlChange: (String) -> Unit,
    onTestServer: (String, String) -> Unit,
    onClearExports: () -> Unit
) {
    var serverUrlDraft by remember(preferences.selfHostedServerUrl) {
        mutableStateOf(preferences.selfHostedServerUrl)
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("Settings & Model Guide", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        }

        // Real Hardware & Codec Detection
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = StudioSurface, border = BorderStroke(1.dp, CinemaCyan.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = CinemaCyan)
                        Text("Detected Device Hardware", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    InfoRow("CPU Cores", "${hardware.cpuCores} cores")
                    InfoRow("Memory (RAM)", "${hardware.availableRamMb} MB free / ${hardware.totalRamMb} MB total")
                    InfoRow("Free Storage", "${hardware.freeStorageMb} MB")
                    InfoRow("H.264 Video Encoder", if (hardware.hasAvcEncoder) hardware.encoderName else "Unavailable")
                    InfoRow("AAC Audio Encoder", if (hardware.hasAacEncoder) "Ready" else "Unavailable")
                    InfoRow("1080p / 4K Support", "${if (hardware.supports1080p) "1080p ✓" else "1080p ✗"}  ·  ${if (hardware.supports4k) "4K ✓" else "4K ✗"}")
                    StudioBadge("Recommended: ${hardware.recommendedMode}", color = StudioEmerald, containerColor = StudioEmeraldContainer)
                }
            }
        }

        // Local Performance & Preferences
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Studio Preferences", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    ToggleRow("Low-Resource Mode (12fps render)", preferences.lowResourceMode, onToggleLowResource)
                    ToggleRow("Auto-Save Projects Locally", preferences.autoSaveEnabled, onToggleAutoSave)
                    ToggleRow("Auto-Duck Music Under Dialogue", preferences.defaultDucking, onToggleDucking)
                }
            }
        }

        // Storage Manager
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("App Storage Used (Media, Audio, Exports)", HardwareDetector.formatBytes(storageUsageBytes))
                    Button(
                        onClick = onClearExports,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioRose.copy(alpha = 0.2f), contentColor = StudioRose),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Clear Rendered Export Cache")
                    }
                }
            }
        }

        // Privacy & Zero-Payment Guarantee
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = StudioEmeraldContainer.copy(alpha = 0.55f), border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = StudioEmerald)
                        Text("Free, Private & Safe Architecture", style = MaterialTheme.typography.titleMedium, color = StudioEmerald)
                    }
                    Text(
                        "• Zero coins, credits, tokens, subscriptions, or ads.\n• Projects, imported clips, recordings, and rendered MP4s stay strictly inside your phone's local storage.\n• Only explicit AI planning prompts are sent to Firebase AI Logic (free tier via App Check, no API keys).\n• Zero broad gallery permissions — uses Android's official Photo Picker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }

        // Installed Offline TTS Languages
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Installed Offline TTS Voices (${installedTtsLanguages.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        if (installedTtsLanguages.isEmpty()) {
                            "No TTS voice metadata reported yet. Install Google Speech Services voice packs in Android Settings for Nigerian, British, French, Arabic, and Chinese accents."
                        } else {
                            installedTtsLanguages.take(18).joinToString(" · ")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Self-Hosted Open-Source Video Server Adapter Config
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioSurface,
                border = BorderStroke(1.dp, AiViolet.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Dns, contentDescription = null, tint = AiViolet)
                        Text("Self-Hosted Open-Source Video Server", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Text(
                        "Optional: Connect your own PC/GPU server running free open-source video models (Wan 2.1, LTX-Video, CogVideoX, SVD, or ComfyUI bridge). Zero paid API keys or subscriptions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = serverUrlDraft,
                        onValueChange = {
                            serverUrlDraft = it
                            onServerUrlChange(it)
                        },
                        label = { Text("Server URL (HTTPS or http://127.0.0.1:8000)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_server_url_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onTestServer(SelfHostedOpenSourceProvider.PROVIDER_ID, serverUrlDraft) },
                            enabled = !providerHealth.isChecking,
                            modifier = Modifier.height(48.dp).testTag("settings_test_server_button")
                        ) {
                            if (providerHealth.isChecking && providerHealth.providerId == SelfHostedOpenSourceProvider.PROVIDER_ID) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = CinemaCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("Testing...")
                            } else {
                                Text("Test Connection")
                            }
                        }
                        val avail = providerHealth.availability.takeIf { providerHealth.providerId == SelfHostedOpenSourceProvider.PROVIDER_ID }
                        if (avail != null) {
                            StudioBadge(
                                avail.statusLabel,
                                color = if (avail.isAvailable) StudioEmerald else StudioRose,
                                containerColor = if (avail.isAvailable) StudioEmeraldContainer else StudioSurface
                            )
                        }
                    }
                    val avail = providerHealth.availability.takeIf { providerHealth.providerId == SelfHostedOpenSourceProvider.PROVIDER_ID }
                    if (avail != null) {
                        Text(avail.detail, style = MaterialTheme.typography.bodySmall, color = if (avail.isAvailable) StudioEmerald else StudioRose)
                    }
                }
            }
        }

        // Open-Source Desktop Video Models Reference
        item {
            StudioSectionHeader(
                title = "Open-Source Video Models (BYO GPU)",
                subtitle = "Free weights you can host locally on a PC and connect above"
            )
        }
        items(ProviderRegistry.openSourceServerCatalog()) { model ->
            Surface(shape = RoundedCornerShape(16.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(model.name, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                        StudioBadge(
                            buildString {
                                if (model.supportsTextToVideo) append("T2V")
                                if (model.supportsTextToVideo && model.supportsImageToVideo) append(" · ")
                                if (model.supportsImageToVideo) append("I2V")
                            },
                            color = AiViolet,
                            containerColor = AiVioletContainer
                        )
                    }
                    Text(model.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("${model.hardwareRequirement} · ${model.licenseNote}", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    Text(model.honestLimitation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Honest Model Compatibility & Open-Source Upgrade Guide
        item {
            StudioSectionHeader(
                title = "AI Engine & Model Matrix",
                subtitle = "Exact status of every active engine & honest desktop upgrade paths"
            )
        }

        items(HardwareDetector.getCapabilityMatrix()) { item ->
            val (badgeColor, badgeBg) = when {
                item.status.contains("Local") -> StudioEmerald to StudioEmeraldContainer
                item.status.contains("Free Cloud") -> CinemaCyan to CinemaCyanContainer
                else -> AiViolet to AiVioletContainer
            }
            Surface(shape = RoundedCornerShape(16.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.capability, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                        StudioBadge(item.status, color = badgeColor, containerColor = badgeBg)
                    }
                    Text(item.activeEngine, style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Note: ${item.hardwareNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
