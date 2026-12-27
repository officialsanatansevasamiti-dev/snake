package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalTopBar
import com.example.ui.theme.RoyalTheme

@Composable
fun PrivacyPolicyScreen(
    canDeleteAccount: Boolean,
    onRequestDeleteAccount: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    val context = LocalContext.current
    val supportEmail = stringResource(R.string.developer_contact_email)

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            RoyalTopBar(
                title = stringResource(R.string.privacy_policy_title),
                subtitle = stringResource(R.string.privacy_policy_subtitle),
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    RoyalCard(goldBorder = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Policy, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(24.dp))
                            Column {
                                Text("DG Snake Royale — Privacy & Policy", style = MaterialTheme.typography.titleMedium, color = extras.goldBright)
                                Text("Developer: DG Developers • Effective: December 27, 2026", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "This Privacy Policy explains how DG Developers collects, uses, protects, and deletes information in DG Snake Royale (Package: dg.sanke.vrxtbk).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                item {
                    PolicySectionCard(
                        title = "1. Account & Profile Information",
                        body = "• Google Sign-In (Firebase Authentication): Stores your Firebase User ID (UID), display name, and optional profile photo URL for cloud sync, friends, and leaderboards.\n" +
                            "• Username & Password Accounts: Stored with salted PBKDF2-HMAC-SHA256 password hashing.\n" +
                            "• Profile Photos: Selected strictly via the zero-permission Android Photo Picker (no broad gallery or storage permission requested)."
                    )
                }

                item {
                    PolicySectionCard(
                        title = "2. Gameplay, Social & Real-Time Voice",
                        body = "• Game Data: Arena scores, match history, achievements, snake skins, friendships, notifications, and moderation reports are stored in Google Cloud Firestore.\n" +
                            "• Voice Chat (Optional): Microphone permission (RECORD_AUDIO) is requested only when you initiate or accept a private/group voice session with accepted friends. Audio streams peer-to-peer and is never recorded or stored on our servers."
                    )
                }

                item {
                    PolicySectionCard(
                        title = "3. Advertising (Google AdMob)",
                        body = "• DG Snake Royale uses Google Mobile Ads (AdMob App ID: ca-app-pub-5402925418465544~1126237495) for Banner, Native Advanced, and optional Rewarded Video ads (such as Revive & 2× Score Bonus).\n" +
                            "• Google AdMob may collect your Device Advertising ID, IP address, coarse diagnostics, and ad interaction data in accordance with Google's Privacy & Terms.\n" +
                            "• Active internet connectivity is required to run the app and serve live multiplayer & ads."
                    )
                }

                item {
                    PolicySectionCard(
                        title = "4. Data Security & Children's Privacy",
                        body = "• All cloud communication uses HTTPS/TLS encryption and strict zero-trust Firestore security rules scoped to authenticated owners.\n" +
                            "• DG Snake Royale is not directed to children under 13 (or applicable regional age) without verified parental consent. Contact us immediately if a child's data needs removal."
                    )
                }

                item {
                    RoyalCard(goldBorder = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(20.dp))
                            Text("5. Account & Data Deletion Policy", style = MaterialTheme.typography.titleMedium, color = extras.goldBright)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "You have full control over your account and data:\n" +
                                "• In-App Instant Deletion: Open Settings → Delete Account & Data (or tap below when signed in) to immediately erase your profile, scores, match history, friendships, notifications, voice sessions, and login account.\n" +
                                "• Web / Email Request: If you uninstalled the app, submit a deletion request to $supportEmail or via the published Account Deletion web page.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:$supportEmail")
                                    putExtra(Intent.EXTRA_SUBJECT, "DG Snake Royale — Privacy / Account Deletion Request")
                                }
                                try {
                                    context.startActivity(mailIntent)
                                } catch (_: Exception) {
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Contact Privacy Support ($supportEmail)", color = extras.goldBright)
                        }

                        if (canDeleteAccount && onRequestDeleteAccount != null) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = onRequestDeleteAccount,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.danger),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("policy_delete_account_button")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Delete My Account & All Data", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySectionCard(title: String, body: String) {
    RoyalCard {
        Text(title, style = MaterialTheme.typography.titleMedium, color = RoyalTheme.extras.goldBright)
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
