package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LocalAccount
import com.example.data.LocalAccountStore
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.theme.RoyalTheme
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    localAccountStore: LocalAccountStore,
    onLocalAuthSuccess: (LocalAccount) -> Unit,
    onCloudAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val extras = RoyalTheme.extras

    var tab by remember { mutableIntStateOf(0) } // 0 = Sign Up, 1 = Sign In
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onCloudAuthSuccess,
            onUnauthenticated = {}
        )
    }

    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_royal_hero_1798301969352) else null
    val previewLogo = if (LocalInspectionMode.current) painterResource(R.drawable.ic_dgsnake_fg) else null

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color(0xFFFAF3E6),
        unfocusedTextColor = Color(0xFFFAF3E6),
        focusedBorderColor = extras.goldBright,
        unfocusedBorderColor = Color(0xFF6B4B57),
        focusedLabelColor = extras.goldBright,
        unfocusedLabelColor = Color(0xFFCBB6BE),
        cursorColor = extras.goldBright,
        focusedContainerColor = Color(0xAA1C0C13),
        unfocusedContainerColor = Color(0x8814080D)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            model = R.drawable.img_royal_hero_1798301969352,
            contentDescription = "Royal Golden Palace background",
            placeholder = previewHero,
            error = previewHero,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x990D0408),
                            Color(0xD812060B),
                            Color(0xFA0A0407)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .widthIn(max = 460.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .border(2.dp, extras.goldBright, CircleShape)
                    .background(Color(0xFF1A050C)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = R.drawable.ic_dgsnake_fg,
                    contentDescription = stringResource(R.string.cd_app_emblem),
                    placeholder = previewLogo,
                    error = previewLogo,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp).clip(CircleShape)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "DG DEVELOPERS",
                style = MaterialTheme.typography.labelSmall,
                color = extras.goldBright
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = Color(0xFFFAF3E6),
                textAlign = TextAlign.Center
            )
            Text(
                text = "No email required • Create your royal identity",
                style = MaterialTheme.typography.bodySmall,
                color = extras.purpleGlow,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xCC180A10),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, extras.borderGold, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrimaryTabRow(
                        selectedTabIndex = tab,
                        containerColor = Color.Transparent,
                        contentColor = extras.goldBright
                    ) {
                        Tab(
                            selected = tab == 0,
                            onClick = { tab = 0; errorMsg = null },
                            text = { Text("Sign Up", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("tab_signup")
                        )
                        Tab(
                            selected = tab == 1,
                            onClick = { tab = 1; errorMsg = null },
                            text = { Text("Sign In", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("tab_signin")
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    if (tab == 0) {
                        // Profile Photo Picker (Zero-permission Android Photo Picker)
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2B121C))
                                .border(2.dp, extras.goldBright, CircleShape)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("pick_avatar_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pickedPhotoUri != null) {
                                AsyncImage(
                                    model = pickedPhotoUri,
                                    contentDescription = "Selected profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.AddAPhoto,
                                        contentDescription = "Choose profile photo",
                                        tint = extras.goldBright,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        "Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9C7CE)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { if (it.length <= 32) fullName = it },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Default.Person, null, tint = extras.gold) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("signup_name_input")
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { if (it.length <= 24) username = it.replace(" ", "") },
                        label = { Text("Username (no email needed)") },
                        leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = extras.gold) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("auth_username_input")
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { if (it.length <= 64) password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = extras.gold) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = extras.gold
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                    )

                    if (errorMsg != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = errorMsg ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF6B8A),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            errorMsg = null
                            isLoading = true
                            scope.launch {
                                val res = if (tab == 0) {
                                    localAccountStore.signUp(fullName, username, password, pickedPhotoUri)
                                } else {
                                    localAccountStore.signIn(username, password)
                                }
                                isLoading = false
                                res.onSuccess { onLocalAuthSuccess(it) }
                                    .onFailure { errorMsg = it.message ?: "Unable to continue" }
                            }
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.gold,
                            contentColor = Color(0xFF1E1202)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("local_auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = Color(0xFF1E1202)
                            )
                        } else {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (tab == 0) "Create Account & Play" else "Sign In & Play",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HorizontalDivider(Modifier.weight(1f), color = Color(0x55D4AF37))
                        Text(
                            text = "  OR ONLINE CLOUD  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBB6BE)
                        )
                        HorizontalDivider(Modifier.weight(1f), color = Color(0x55D4AF37))
                    }
                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            errorMsg = null
                            isGoogleLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isGoogleLoading = false
                                    onCloudAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isGoogleLoading = false
                                    errorMsg = "$msg — You can still Sign Up above with Username & Password to play immediately!"
                                },
                                onAuthCancelled = {
                                    isGoogleLoading = false
                                    errorMsg = "Google Sign-In unavailable on this device. Use Username & Password above to play right away!"
                                }
                            )
                        },
                        enabled = !isGoogleLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = extras.goldBright)
                        } else {
                            Icon(Icons.Default.Cloud, null, tint = extras.goldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Optional: Google Cloud Sync", color = extras.goldBright)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Online Required • 3D Royal Arena • Cloud & Live Ads",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFA8909A),
                textAlign = TextAlign.Center
            )
            TextButton(
                onClick = { showPrivacyPolicy = true },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("auth_privacy_policy_button")
            ) {
                Icon(Icons.Default.Policy, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Privacy Policy & Data Deletion", color = extras.goldBright)
            }
        }

        if (showPrivacyPolicy) {
            PrivacyPolicyScreen(
                canDeleteAccount = false,
                onBack = { showPrivacyPolicy = false }
            )
        }
    }
}
