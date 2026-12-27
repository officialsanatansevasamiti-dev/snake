package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.GraphicsQuality
import com.example.data.PrivateUser
import com.example.data.RoyalPreferences
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.RoyalTopBar
import com.example.ui.theme.RoyalTheme
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    prefs: RoyalPreferences,
    user: PrivateUser?,
    onThemeChange: (ThemeMode) -> Unit,
    onMusicVolume: (Float) -> Unit,
    onSfxVolume: (Float) -> Unit,
    onMuted: (Boolean) -> Unit,
    onBgMusic: (Boolean) -> Unit,
    onGraphics: (GraphicsQuality) -> Unit,
    onPrivacy: (Boolean, Boolean) -> Unit,
    onSaveIce: (stun: String, turn: String, user: String, cred: String) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras

    var stunUrl by remember(prefs.stunServerUrl) { mutableStateOf(prefs.stunServerUrl) }
    var turnUrl by remember(prefs.turnServerUrl) { mutableStateOf(prefs.turnServerUrl) }
    var turnUser by remember(prefs.turnUsername) { mutableStateOf(prefs.turnUsername) }
    var turnCred by remember(prefs.turnCredential) { mutableStateOf(prefs.turnCredential) }

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Settings", subtitle = "Royal themes, audio, 3D & privacy", onBack = onBack)

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Theme selection (Dark Royal / Light Royal / System)
                item {
                    RoyalCard(goldBorder = true) {
                        Text("Royal Interface Theme", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Instant switching saved automatically across sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    label = { Text(mode.label, maxLines = 1) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Orchestral Music & SFX settings
                item {
                    RoyalCard {
                        Text("Orchestral Soundtrack & Audio", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        ToggleRow("Continuous Background Music", prefs.backgroundMusicEnabled, onBgMusic)
                        ToggleRow("Mute All Audio", prefs.audioMuted, onMuted)
                        Spacer(Modifier.height(6.dp))
                        Text("Music Volume: ${(prefs.musicVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = prefs.musicVolume, onValueChange = onMusicVolume)
                        Text("Sound Effects Volume: ${(prefs.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = prefs.sfxVolume, onValueChange = onSfxVolume)
                    }
                }

                // Adaptive 3D Graphics Quality
                item {
                    RoyalCard {
                        Text("3D Graphics Quality", style = MaterialTheme.typography.titleMedium)
                        Text("Adjust detail & weather particle density for smooth battery life.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = prefs.graphicsQuality == q,
                                    onClick = { onGraphics(q) },
                                    label = { Text(q.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                // Privacy & Player Safety
                item {
                    RoyalCard {
                        Text("Privacy & Safety Controls", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        ToggleRow(
                            "Allow Incoming Friend Requests",
                            user?.allowFriendRequests ?: true
                        ) { onPrivacy(it, user?.allowVoiceFromFriends ?: true) }
                        ToggleRow(
                            "Allow Voice Invites from Friends",
                            user?.allowVoiceFromFriends ?: true
                        ) { onPrivacy(user?.allowFriendRequests ?: true, it) }
                    }
                }

                // Real WebRTC STUN/TURN Server Configuration
                item {
                    RoyalCard {
                        Text("Voice Network (STUN / TURN)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Signaling runs over Cloud Firestore. Enter a TURN relay (e.g., coturn) for cross-NAT cellular voice media.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = stunUrl, onValueChange = { stunUrl = it }, label = { Text("STUN URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = turnUrl, onValueChange = { turnUrl = it }, label = { Text("TURN URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = turnUser, onValueChange = { turnUser = it }, label = { Text("TURN Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = turnCred, onValueChange = { turnCred = it }, label = { Text("TURN Credential") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        RoyalGoldButton(
                            text = "Save Voice Network Config",
                            onClick = { onSaveIce(stunUrl, turnUrl, turnUser, turnCred) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Legal, Privacy Policy & Account Deletion
                item {
                    RoyalCard(goldBorder = true) {
                        Text("Legal, Privacy & Account", style = MaterialTheme.typography.titleMedium, color = extras.goldBright)
                        Text(
                            "Review our Privacy Policy or permanently delete your account and all game data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenPrivacyPolicy,
                            border = BorderStroke(1.dp, extras.goldBright),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_privacy_policy_button")
                        ) {
                            Icon(Icons.Default.Policy, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Privacy Policy & Terms", color = extras.goldBright)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDeleteAccount,
                            border = BorderStroke(1.dp, extras.danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_delete_account_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = extras.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete Account & All Data", color = extras.danger)
                        }
                    }
                }

                // Sign Out
                item {
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.danger),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
