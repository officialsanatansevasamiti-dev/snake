package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.RoyalAdsManager
import com.example.data.AppScreen
import com.example.data.GraphicsQuality
import com.example.data.PrivateUser
import com.example.data.findSkin
import com.example.data.findWorld
import com.example.game3d.RoyalArenaRenderer
import com.example.game3d.SnakeSimulation
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.RoyalNativeAdCard
import com.example.ui.components.RoyalRewardBoostCard
import com.example.ui.components.SkinColorBadge
import com.example.ui.theme.RoyalTheme
import com.example.ui.theme.ThemeMode
import androidx.compose.ui.res.stringResource

private data class MenuTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: AppScreen,
    val tag: String
)

@Composable
fun MainMenuScreen(
    user: PrivateUser?,
    activeArenaId: String,
    livePlayerCount: Int,
    unreadNotifications: Int,
    graphicsQuality: GraphicsQuality,
    onPlayNow: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onToggleTheme: (ThemeMode) -> Unit,
    nextMatchDoubleBoost: Boolean = false,
    onGrantDoubleBoost: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val extras = RoyalTheme.extras
    val world = findWorld(activeArenaId)
    val skin = findSkin(user?.selectedSkinId ?: "golden_royal")
    val rewardedReady by RoyalAdsManager.rewardedReady.collectAsStateWithLifecycle()
    val adUnavailableText = stringResource(R.string.ad_unavailable_toast)

    val sim = remember { SnakeSimulation() }
    val renderer = remember { RoyalArenaRenderer(sim, menuPreview = true) }
    sim.localSkinId = skin.id
    renderer.worldSpec = world
    renderer.quality = graphicsQuality

    var glViewRef = remember<GLSurfaceView?> { null }
    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    val tiles = remember(livePlayerCount) {
        listOf(
            MenuTile("Friends", "Circle & requests", Icons.Default.Groups, AppScreen.FRIENDS, "menu_friends"),
            MenuTile("Live Players", "$livePlayerCount in arena", Icons.Default.Public, AppScreen.LIVE_PLAYERS, "menu_live_players"),
            MenuTile("Snake Collection", "12 3D skins", Icons.Default.Palette, AppScreen.SKINS, "menu_skins"),
            MenuTile("Arena Selection", "8 royal worlds", Icons.Default.WorkspacePremium, AppScreen.ARENAS, "menu_arenas"),
            MenuTile("Leaderboards", "Global & arena", Icons.Default.Leaderboard, AppScreen.LEADERBOARDS, "menu_leaderboards"),
            MenuTile("Voice Rooms", "Private & group", Icons.Default.RecordVoiceOver, AppScreen.VOICE_ROOMS, "menu_voice"),
            MenuTile("Player Profile", "Identity & history", Icons.Default.Person, AppScreen.PROFILE, "menu_profile"),
            MenuTile("Achievements", "Royal decrees", Icons.Default.EmojiEvents, AppScreen.ACHIEVEMENTS, "menu_achievements"),
            MenuTile("Settings", "Theme, audio & 3D", Icons.Default.Settings, AppScreen.SETTINGS, "menu_settings")
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real animated 3D royal environment rendered behind the menu!
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            extras.backdropStart.copy(alpha = if (extras.isDark) 0.56f else 0.45f),
                            Color.Transparent,
                            extras.backdropStart.copy(alpha = if (extras.isDark) 0.88f else 0.84f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Top Identity & Quick Utility Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoyalAvatar(
                    avatarUrl = user?.avatarUrl,
                    username = user?.username ?: "Royal",
                    size = 44.dp,
                    online = true,
                    crowned = (user?.crownsWon ?: 0L) > 0L
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.username ?: "Royal Player",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user?.playerCode ?: "Syncing ID...",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.goldBright
                    )
                }
                IconButton(
                    onClick = {
                        onToggleTheme(if (extras.isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                    },
                    modifier = Modifier.testTag("theme_quick_toggle")
                ) {
                    Icon(
                        imageVector = if (extras.isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Switch theme",
                        tint = extras.gold
                    )
                }
                IconButton(
                    onClick = { onNavigate(AppScreen.NOTIFICATIONS) },
                    modifier = Modifier.testTag("menu_notifications")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge { Text(unreadNotifications.coerceAtMost(99).toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = extras.gold
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(span = { GridItemSpan(2) }) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp)
                    ) {
                        Text(
                            text = "DG DEVELOPERS",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.goldBright
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "DG SNAKE ROYALE",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "RULE THE ARENA. OWN THE CROWN.",
                            style = MaterialTheme.typography.labelMedium,
                            color = extras.purpleGlow
                        )
                        Spacer(Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = extras.surfaceGlass,
                            modifier = Modifier
                                .border(1.dp, extras.borderGold, RoundedCornerShape(99.dp))
                                .clickable { onNavigate(AppScreen.ARENAS) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SkinColorBadge(skin = skin, size = 18.dp)
                                Text(
                                    text = "${world.name}  •  ${skin.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))

                        RoyalGoldButton(
                            text = "PLAY NOW",
                            icon = Icons.Default.PlayArrow,
                            onClick = onPlayNow,
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .testTag("play_now_button")
                        )
                    }
                }

                // Optional rewarded perk card: players willingly watch a short video for 2x Score Start
                item(span = { GridItemSpan(2) }) {
                    RoyalRewardBoostCard(
                        boostActive = nextMatchDoubleBoost,
                        adReady = rewardedReady,
                        onWatchAd = {
                            RoyalAdsManager.showRewardedAd(
                                context = context,
                                onEarnedReward = onGrantDoubleBoost,
                                onDismissedWithoutReward = {
                                    onShowToast("Watch the full video to unlock 2× Score Start.")
                                },
                                onUnavailable = {
                                    onShowToast(adUnavailableText)
                                }
                            )
                        },
                        modifier = Modifier.testTag("menu_double_boost_card")
                    )
                }

                items(tiles) { tile ->
                    RoyalCard(
                        goldBorder = tile.screen == AppScreen.VOICE_ROOMS || tile.screen == AppScreen.LIVE_PLAYERS,
                        onClick = { onNavigate(tile.screen) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(tile.tag)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(extras.surfaceElevated)
                                    .border(1.dp, extras.borderGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tile.icon, contentDescription = null, tint = extras.gold, modifier = Modifier.size(21.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tile.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Tasteful Native Advanced Ad at bottom of scrollable menu grid (auto-collapses if unavailable)
                item(span = { GridItemSpan(2) }) {
                    RoyalNativeAdCard(
                        showMedia = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
