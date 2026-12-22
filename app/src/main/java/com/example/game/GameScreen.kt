package com.example.game

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldBoost
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldenAmber
import com.example.ui.theme.HeroBlue
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SpiderRed
import com.example.ui.theme.SpiderRedBright
import com.example.ui.theme.SpiderRedDark
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WebCyan
import com.example.ui.theme.WebWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SpiderGameScreen(viewModel: SpiderGameViewModel) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val shopOpen by viewModel.shopOpen.collectAsStateWithLifecycle()
    val shopTab by viewModel.shopTab.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep one GLSurfaceView instance cleanly synced to lifecycle
    val glSurfaceView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            val renderer = SpiderGlRenderer(
                engine = viewModel.engine,
                onSnapshot = { snap -> viewModel.onEngineSnapshot(snap) },
            )
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onHostPause()
                    glSurfaceView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Back button behavior for secondary overlays
    BackHandler(enabled = shopOpen || hud.phase != GamePhase.MENU) {
        if (shopOpen) {
            viewModel.closeShop()
        } else {
            when (hud.phase) {
                GamePhase.PLAYING -> viewModel.togglePause()
                GamePhase.PAUSED -> viewModel.returnToMenu()
                GamePhase.PLANET_CRASH -> Unit
                GamePhase.GAME_OVER -> viewModel.returnToMenu()
                GamePhase.VICTORY -> viewModel.returnToMenu()
                GamePhase.MENU -> Unit
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MidnightNavy)) {
        // Real-time 3D OpenGL ES city & Spider-Man viewport
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize(),
        )

        // Kinetic radial speed lines overlay at high velocity!
        if (hud.phase == GamePhase.PLAYING && hud.speedFactor > 0.12f) {
            SpeedLinesOverlay(
                intensity = hud.speedFactor,
                isZipping = hud.isZipping,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Red damage flash when struck by Magneto's magnetic metal debris
        if (hud.hitFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SpiderRed.copy(alpha = (hud.hitFlashAlpha * 0.45f).coerceIn(0f, 0.55f))),
            )
        }

        // Golden-cyan heroic flash when slamming into Magneto & cracking the bomb!
        if (hud.strikeFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GoldenAmber.copy(alpha = (hud.strikeFlashAlpha * 0.42f).coerceIn(0f, 0.5f))),
            )
        }

        // Subtle atmospheric vignette for legible HUD over bright sunset sky
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x660B132B),
                            Color.Transparent,
                            Color.Transparent,
                            Color(0x880B132B),
                        )
                    )
                )
        )

        when (hud.phase) {
            GamePhase.MENU -> {
                MenuOverlay(
                    hud = hud,
                    onPlayBoss = { viewModel.startGame(GameMode.BOSS) },
                    onPlayRace = { viewModel.startGame(GameMode.RACE) },
                    onPlayFree = { viewModel.startGame(GameMode.FREE) },
                    onSelectSky = { viewModel.setSkyTheme(it) },
                    onToggleSound = { viewModel.toggleSound() },
                    onOpenShop = { tab -> viewModel.openShop(tab) },
                )
            }

            GamePhase.PLAYING -> {
                PlayingHud(
                    hud = hud,
                    onPause = { viewModel.togglePause() },
                    onToggleSound = { viewModel.toggleSound() },
                    onSwingChanged = { viewModel.setSwingHeld(it) },
                    onSteerChanged = { viewModel.setSteerX(it) },
                    onZipClick = { viewModel.requestWebZip() },
                )
            }

            GamePhase.PAUSED -> {
                PauseOverlay(
                    hud = hud,
                    onResume = { viewModel.togglePause() },
                    onRestart = { viewModel.startGame(hud.mode) },
                    onHome = { viewModel.returnToMenu() },
                    onSelectSky = { viewModel.setSkyTheme(it) },
                )
            }

            GamePhase.PLANET_CRASH -> {
                PlanetCrashBanner()
            }

            GamePhase.GAME_OVER -> {
                GameOverOverlay(
                    hud = hud,
                    isVictory = false,
                    onRetry = { viewModel.startGame(hud.mode) },
                    onOpenShop = { tab -> viewModel.openShop(tab) },
                    onHome = { viewModel.returnToMenu() },
                )
            }

            GamePhase.VICTORY -> {
                GameOverOverlay(
                    hud = hud,
                    isVictory = true,
                    onRetry = { viewModel.startGame(hud.mode) },
                    onOpenShop = { tab -> viewModel.openShop(tab) },
                    onHome = { viewModel.returnToMenu() },
                )
            }
        }

        if (shopOpen) {
            UpgradeShopOverlay(
                hud = hud,
                activeTab = shopTab,
                onSelectTab = { tab -> viewModel.selectShopTab(tab) },
                onPurchase = { type -> viewModel.purchaseUpgrade(type) },
                onSelectOrBuySuit = { suit -> viewModel.selectOrBuySuit(suit) },
                onClose = { viewModel.closeShop() },
            )
        }
    }
}

@Composable
private fun SpeedLinesOverlay(
    intensity: Float,
    isZipping: Boolean,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "speed_lines")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(260, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "speed_phase",
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.48f
        val maxR = size.maxDimension * 0.72f
        val count = 18
        val alpha = (intensity * 0.34f + if (isZipping) 0.25f else 0f).coerceIn(0f, 0.55f)
        val tint = if (isZipping) Color(0xFF7DD3FC).copy(alpha = alpha) else Color.White.copy(alpha = alpha)

        for (i in 0 until count) {
            val angle = (i * (2f * PI.toFloat() / count)) + phase * 0.35f
            val innerFrac = 0.56f + ((i * 37) % 10) * 0.025f
            val start = Offset(
                cx + cos(angle) * maxR * innerFrac,
                cy + sin(angle) * maxR * innerFrac,
            )
            val end = Offset(
                cx + cos(angle) * maxR,
                cy + sin(angle) * maxR,
            )
            drawLine(
                color = tint,
                start = start,
                end = end,
                strokeWidth = if (isZipping) 4.5f else 2.8f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MenuOverlay(
    hud: HudSnapshot,
    onPlayBoss: () -> Unit,
    onPlayRace: () -> Unit,
    onPlayFree: () -> Unit,
    onSelectSky: (SkyTheme) -> Unit,
    onToggleSound: () -> Unit,
    onOpenShop: (ShopTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        // Top utility bar
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Best score pill
            if (hud.bestScore > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GoldenAmber.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = GoldenAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.best_score)} ${hud.bestScore}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldenAmber,
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Coins + Upgrade Shop entry button
                Surface(
                    onClick = { onOpenShop(ShopTab.UPGRADES) },
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC241808),
                    border = BorderStroke(1.2.dp, GoldenAmber.copy(alpha = 0.8f)),
                    modifier = Modifier.testTag("menu_shop_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = stringResource(R.string.upgrades_button),
                            tint = GoldenAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${hud.totalCoins}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldenAmber,
                        )
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            tint = WebWhite,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, CircleShape)
                        .testTag("menu_sound_button"),
                ) {
                    Icon(
                        imageVector = if (hud.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(R.string.sound_on),
                        tint = WebWhite,
                    )
                }
            }
        }

        // Dramatic Hero Title at upper third
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SpiderRed.copy(alpha = 0.92f),
            ) {
                Text(
                    text = stringResource(R.string.game_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = WebWhite,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "SPIDER SWING 3D",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                ),
                color = WebWhite,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            // Quick Suit Selector pill right under title (live 3D hero preview below!)
            Surface(
                onClick = { onOpenShop(ShopTab.SUITS) },
                shape = RoundedCornerShape(50),
                color = GlassSurface,
                border = BorderStroke(1.dp, WebWhite.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("menu_suits_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuitMiniSwatch(suit = hud.selectedSuit, modifier = Modifier.size(22.dp))
                    Text(
                        text = "${stringResource(R.string.suits_button)}: ${stringResource(suitNameRes(hud.selectedSuit))}",
                        style = MaterialTheme.typography.labelLarge,
                        color = WebWhite,
                    )
                    Icon(
                        imageVector = Icons.Default.Checkroom,
                        contentDescription = stringResource(R.string.suits_button),
                        tint = GoldenAmber,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Bottom action deck (leaves middle completely open to admire Spider-Man swinging!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sky atmosphere selector chips
            SkyThemeSelector(
                selected = hud.skyTheme,
                onSelect = onSelectSky,
            )

            // Featured Final Boss Battle button!
            Button(
                onClick = onPlayBoss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("play_boss_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SpiderRed),
                border = BorderStroke(1.5.dp, GoldenAmber.copy(alpha = 0.85f)),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = GoldenAmber,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.play_boss),
                    style = MaterialTheme.typography.titleLarge,
                    color = WebWhite,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onPlayRace,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(52.dp)
                        .testTag("play_race_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, WebWhite.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GlassSurface,
                        contentColor = WebWhite,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.play_race),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onPlayFree,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("play_free_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, WebWhite.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GlassSurface,
                        contentColor = WebWhite,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.play_free),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Text(
                text = stringResource(R.string.tip_boss),
                style = MaterialTheme.typography.bodyMedium,
                color = WebWhite.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun SkyThemeSelector(
    selected: SkyTheme,
    onSelect: (SkyTheme) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SkyChip(
            label = stringResource(R.string.sky_ruined),
            icon = Icons.Default.LocalFireDepartment,
            selected = selected == SkyTheme.RUINED,
            onClick = { onSelect(SkyTheme.RUINED) },
            testTag = "sky_ruined_chip",
        )
        SkyChip(
            label = stringResource(R.string.sky_sunset),
            icon = Icons.Outlined.WbTwilight,
            selected = selected == SkyTheme.SUNSET,
            onClick = { onSelect(SkyTheme.SUNSET) },
            testTag = "sky_sunset_chip",
        )
        SkyChip(
            label = stringResource(R.string.sky_day),
            icon = Icons.Default.WbSunny,
            selected = selected == SkyTheme.DAY,
            onClick = { onSelect(SkyTheme.DAY) },
            testTag = "sky_day_chip",
        )
        SkyChip(
            label = stringResource(R.string.sky_night),
            icon = Icons.Outlined.DarkMode,
            selected = selected == SkyTheme.NIGHT,
            onClick = { onSelect(SkyTheme.NIGHT) },
            testTag = "sky_night_chip",
        )
    }
}

@Composable
private fun SkyChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) HeroBlue else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) WebWhite else TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) WebWhite else TextSecondary,
            )
        }
    }
}

@Composable
private fun PlayingHud(
    hud: HudSnapshot,
    onPause: () -> Unit,
    onToggleSound: () -> Unit,
    onSwingChanged: (Boolean) -> Unit,
    onSteerChanged: (Float) -> Unit,
    onZipClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // --- TOP HUD BAR ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left: Score, Combo & Speedometer
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.score_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "${hud.score}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = WebWhite,
                            )
                        }
                        if (hud.combo > 1) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GoldenAmber,
                            ) {
                                Text(
                                    text = stringResource(R.string.combo_format, hud.combo),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MidnightNavy,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                // Speed, Distance & Coins capsule
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GlassSurface,
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = if (hud.speedKmh >= 115) GoldenAmber else WebCyan,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${stringResource(R.string.speed_kmh_format, hud.speedKmh)} ${stringResource(R.string.speed_unit)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hud.speedKmh >= 115) GoldenAmber else WebWhite,
                            )
                            Text(
                                text = "• ${stringResource(R.string.distance_meters_format, hud.distanceMeters)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xBB241808),
                        border = BorderStroke(1.dp, GoldenAmber.copy(alpha = 0.7f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MonetizationOn,
                                contentDescription = stringResource(R.string.coins_label),
                                tint = GoldenAmber,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${hud.totalCoins}",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldenAmber,
                            )
                        }
                    }
                }
            }

            // Right: Timer (Race mode) + Anchor Lock indicator + Pause/Sound
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hud.mode == GameMode.RACE) {
                        val urgent = hud.timeRemainingSec <= 12f
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (urgent) SpiderRed else GlassSurface,
                            border = BorderStroke(1.dp, if (urgent) GoldenAmber else GlassBorder),
                        ) {
                            Text(
                                text = "${hud.timeRemainingSec.roundToInt()}s",
                                style = MaterialTheme.typography.titleLarge,
                                color = WebWhite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, CircleShape)
                            .testTag("hud_sound_button"),
                    ) {
                        Icon(
                            imageVector = if (hud.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.sound_on),
                            tint = WebWhite,
                        )
                    }

                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, CircleShape)
                            .testTag("pause_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = stringResource(R.string.pause_desc),
                            tint = WebWhite,
                        )
                    }
                }

                // Live Anchor Lock status badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (hud.hasAnchorLock || hud.isSwinging) {
                        SpiderRed.copy(alpha = 0.85f)
                    } else {
                        GlassSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hud.hasAnchorLock || hud.isSwinging) WebWhite.copy(alpha = 0.7f) else GlassBorder,
                    ),
                ) {
                    Text(
                        text = if (hud.hasAnchorLock || hud.isSwinging) {
                            stringResource(R.string.anchor_ready)
                        } else {
                            stringResource(R.string.anchor_scanning)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = WebWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // --- BOSS STATUS BAR (Magneto HP, Giant Bomb Timer & Distance!) ---
        if (hud.bossActive) {
            BossStatusCard(
                health = hud.bossHealth,
                maxHealth = hud.bossMaxHealth,
                distanceMeters = hud.bossDistanceMeters,
                inStrikeRange = hud.bossInStrikeRange,
                bombTimerSec = hud.bossBombTimerSec,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 108.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .testTag("boss_status_card"),
            )
        }

        // --- CENTER FEEDBACK POPUP ("¡PERFECTO!", "¡IMPACTO AL JEFE!", "¡ANILLO!") ---
        AnimatedContent(
            targetState = hud.lastFeedback,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.55f)) + fadeIn(tween(120))) togetherWith
                    (scaleOut(tween(180)) + fadeOut(tween(180)))
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (hud.bossActive) 196.dp else 128.dp),
            label = "feedback_badge",
        ) { event ->
            if (event != null) {
                val (labelRes, badgeColor) = when (event.type) {
                    FeedbackType.PERFECT -> R.string.feedback_perfect to GoldenAmber
                    FeedbackType.ZIP -> R.string.feedback_zip to WebCyan
                    FeedbackType.RING -> R.string.feedback_ring to EmeraldBoost
                    FeedbackType.FLIP -> R.string.feedback_flip to SpiderRedBright
                    FeedbackType.BOUNCE -> R.string.feedback_bounce to WebWhite
                    FeedbackType.BOOST -> R.string.feedback_boost to GoldenAmber
                    FeedbackType.BOSS_STRIKE -> R.string.feedback_boss_strike to GoldenAmber
                    FeedbackType.BOSS_HIT -> R.string.feedback_boss_hit to SpiderRedBright
                    FeedbackType.BOSS_CLOSE -> R.string.feedback_boss_close to WebCyan
                    FeedbackType.COIN -> R.string.feedback_coin to GoldenAmber
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = badgeColor,
                    )
                    if (event.bonusPoints > 0) {
                        Text(
                            text = "+${event.bonusPoints}",
                            style = MaterialTheme.typography.labelLarge,
                            color = WebWhite,
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(1.dp))
            }
        }

        // --- BOTTOM ERGONOMIC TOUCH CONTROLS ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left: Smooth drag-steering thumb pad
            SteerThumbPad(
                onSteerChanged = onSteerChanged,
                modifier = Modifier.testTag("steer_pad"),
            )

            // Right: WEB ZIP secondary button + giant tactile HOLD-TO-SWING "RED" trigger
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                WebZipButton(
                    charge = hud.zipCharge,
                    onClick = onZipClick,
                    modifier = Modifier.testTag("zip_button"),
                )
                WebSwingHoldButton(
                    isSwinging = hud.isSwinging,
                    hasAnchor = hud.hasAnchorLock,
                    onSwingChanged = onSwingChanged,
                    modifier = Modifier.testTag("web_swing_button"),
                )
            }
        }
    }
}

@Composable
private fun SteerThumbPad(
    onSteerChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffsetX by remember { mutableFloatStateOf(0f) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = modifier
                .size(width = 132.dp, height = 78.dp)
                .clip(RoundedCornerShape(39.dp))
                .background(GlassSurface)
                .border(1.5.dp, GlassBorder, RoundedCornerShape(39.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val maxRange = (size.width * 0.36f).coerceAtLeast(1f)
                        val center = size.width * 0.5f

                        fun updateFromX(x: Float) {
                            val raw = ((x - center) / maxRange).coerceIn(-1f, 1f)
                            knobOffsetX = raw * maxRange
                            onSteerChanged(raw)
                        }

                        updateFromX(down.position.x)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null && change.pressed) {
                                updateFromX(change.position.x)
                            } else {
                                break
                            }
                        } while (true)

                        knobOffsetX = 0f
                        onSteerChanged(0f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Subtle directional chevrons
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("‹", style = MaterialTheme.typography.titleLarge, color = WebWhite.copy(alpha = 0.5f))
                Text("›", style = MaterialTheme.typography.titleLarge, color = WebWhite.copy(alpha = 0.5f))
            }

            // Responsive draggable thumb knob
            Box(
                modifier = Modifier
                    .offset { IntOffset(knobOffsetX.roundToInt(), 0) }
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(HeroBlue.copy(alpha = 0.88f))
                    .border(2.dp, WebWhite.copy(alpha = 0.85f), CircleShape),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.steer_hint),
            style = MaterialTheme.typography.labelSmall,
            color = WebWhite.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun WebZipButton(
    charge: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = charge >= 0.99f
    Box(
        modifier = modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(if (ready) HeroBlue else GlassSurface)
            .clickable(enabled = ready, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Circular recharge progress ring
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 5f),
            )
            drawArc(
                color = if (ready) WebCyan else GoldenAmber,
                startAngle = -90f,
                sweepAngle = 360f * charge.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = stringResource(R.string.zip_button),
                tint = if (ready) WebWhite else TextSecondary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.zip_button),
                style = MaterialTheme.typography.labelSmall,
                color = if (ready) WebWhite else TextSecondary,
            )
        }
    }
}

@Composable
private fun WebSwingHoldButton(
    isSwinging: Boolean,
    hasAnchor: Boolean,
    onSwingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "anchor_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "ring_scale",
    )

    Box(
        modifier = modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (isSwinging || pressed) {
                        listOf(SpiderRedBright, SpiderRedDark)
                    } else {
                        listOf(SpiderRed, Color(0xFF8B0D12))
                    }
                )
            )
            .border(
                width = if (hasAnchor || isSwinging) 3.dp else 1.5.dp,
                color = if (isSwinging) GoldenAmber else if (hasAnchor) WebWhite else GlassBorder,
                shape = CircleShape,
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onSwingChanged(true)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                    } while (true)
                    pressed = false
                    onSwingChanged(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Stylized radial web ring drawn directly on the swing button
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val r = size.minDimension * 0.46f * (if (hasAnchor && !isSwinging) ringScale else 1f)
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(
                color = Color.White.copy(alpha = if (isSwinging) 0.65f else 0.25f),
                radius = r,
                center = c,
                style = Stroke(width = 2.5f),
            )
            for (i in 0 until 8) {
                val a = i * (PI / 4.0)
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = c,
                    end = Offset(
                        c.x + (cos(a) * r).toFloat(),
                        c.y + (sin(a) * r).toFloat(),
                    ),
                    strokeWidth = 1.6f,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.web_button),
                style = MaterialTheme.typography.headlineMedium,
                color = WebWhite,
            )
            Text(
                text = stringResource(R.string.web_hold_hint),
                style = MaterialTheme.typography.labelSmall,
                color = WebWhite.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
    onSelectSky: (SkyTheme) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990B132B))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xEE141E38),
            border = BorderStroke(1.5.dp, GlassBorder),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WebWhite,
                )
                SkyThemeSelector(selected = hud.skyTheme, onSelect = onSelectSky)

                Button(
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("resume_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SpiderRed),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.resume), style = MaterialTheme.typography.titleLarge)
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pause_restart_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = WebWhite)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.restart), color = WebWhite, style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onHome,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pause_home_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = WebWhite)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home), color = WebWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun BossStatusCard(
    health: Int,
    maxHealth: Int,
    distanceMeters: Int,
    inStrikeRange: Boolean,
    bombTimerSec: Float,
    modifier: Modifier = Modifier,
) {
    val urgent = bombTimerSec <= 15f
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xCC1E1028),
        border = BorderStroke(
            width = if (inStrikeRange) 2.dp else 1.2.dp,
            color = if (inStrikeRange) GoldenAmber else if (urgent) SpiderRedBright else Color(0xFF9333EA),
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (urgent) SpiderRedBright else GoldenAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.boss_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = WebWhite,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (urgent) SpiderRed else Color(0x660B132B),
                ) {
                    Text(
                        text = stringResource(R.string.boss_bomb_timer_format, bombTimerSec.roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (urgent) WebWhite else GoldenAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // 3 Boss Shield / Bomb integrity segments
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (i in 0 until maxHealth) {
                    val active = i < health
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (active) Color(0xFFC026D3) else Color(0x44FFFFFF),
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (inStrikeRange) {
                        stringResource(R.string.boss_strike_prompt)
                    } else {
                        stringResource(R.string.boss_approach_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (inStrikeRange) GoldenAmber else WebCyan,
                )
                Text(
                    text = stringResource(R.string.boss_distance_format, distanceMeters),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (inStrikeRange) GoldenAmber else WebWhite,
                )
            }
        }
    }
}

@Composable
private fun PlanetCrashBanner() {
    val pulse = rememberInfiniteTransition(label = "crash_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(220), RepeatMode.Reverse),
        label = "crash_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 64.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .testTag("planet_crash_banner"),
            shape = RoundedCornerShape(20.dp),
            color = SpiderRed.copy(alpha = 0.88f * alpha),
            border = BorderStroke(2.dp, GoldenAmber.copy(alpha = alpha)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = GoldenAmber,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.planet_crash_banner),
                    style = MaterialTheme.typography.titleLarge,
                    color = WebWhite,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    isVictory: Boolean,
    onRetry: () -> Unit,
    onOpenShop: (ShopTab) -> Unit,
    onHome: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA0B132B))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xF0141E38),
            border = BorderStroke(
                1.5.dp,
                when {
                    isVictory || hud.isNewRecord -> GoldenAmber
                    hud.planetCrashed || hud.bossActive -> SpiderRedBright
                    else -> GlassBorder
                },
            ),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(visible = isVictory || hud.isNewRecord) {
                    Surface(shape = RoundedCornerShape(50), color = GoldenAmber) {
                        Text(
                            text = if (isVictory) {
                                stringResource(R.string.victory_subtitle)
                            } else {
                                stringResource(R.string.new_record)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MidnightNavy,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                }
                Text(
                    text = when {
                        isVictory -> stringResource(R.string.victory_title)
                        hud.planetCrashed -> stringResource(R.string.planet_crash_title)
                        hud.bossActive -> stringResource(R.string.bomb_detonated_title)
                        else -> stringResource(R.string.game_over_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = when {
                        isVictory -> EmeraldBoost
                        hud.planetCrashed -> SpiderRedBright
                        else -> WebWhite
                    },
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${hud.score}",
                    style = MaterialTheme.typography.displayLarge,
                    color = GoldenAmber,
                )

                // Coins earned pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC241808),
                    border = BorderStroke(1.dp, GoldenAmber.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = stringResource(R.string.coins_label),
                            tint = GoldenAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "+${hud.runCoins}  •  ${hud.totalCoins} ${stringResource(R.string.coins_label)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldenAmber,
                        )
                    }
                }

                // Stats grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.best_score),
                        value = "${hud.bestScore}",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.max_speed_label),
                        value = "${hud.maxSpeedKmh}",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.rings_label),
                        value = "${hud.ringsCollected}",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.max_combo_label),
                        value = stringResource(R.string.combo_format, hud.maxCombo),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("retry_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SpiderRed),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.restart), style = MaterialTheme.typography.titleLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onOpenShop(ShopTab.UPGRADES) },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_shop_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, GoldenAmber.copy(alpha = 0.85f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0x88241808),
                            contentColor = GoldenAmber,
                        ),
                    ) {
                        Icon(Icons.Default.Upgrade, contentDescription = null, tint = GoldenAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.upgrades_button), color = GoldenAmber, style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = { onOpenShop(ShopTab.SUITS) },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_suits_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, WebCyan.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0x660B1E36),
                            contentColor = WebCyan,
                        ),
                    ) {
                        Icon(Icons.Default.Checkroom, contentDescription = null, tint = WebCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.suits_button), color = WebCyan, style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedButton(
                    onClick = onHome,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("gameover_home_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = WebWhite)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.home), color = WebWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun UpgradeShopOverlay(
    hud: HudSnapshot,
    activeTab: ShopTab,
    onSelectTab: (ShopTab) -> Unit,
    onPurchase: (UpgradeType) -> Unit,
    onSelectOrBuySuit: (SpiderSuit) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2070C1E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .testTag("upgrade_shop_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xF5121B36),
            border = BorderStroke(1.5.dp, GoldenAmber.copy(alpha = 0.65f)),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.upgrades_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = WebWhite,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MonetizationOn,
                                contentDescription = stringResource(R.string.coins_label),
                                tint = GoldenAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${hud.totalCoins} ${stringResource(R.string.coins_label)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldenAmber,
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, CircleShape)
                            .testTag("shop_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close_label),
                            tint = WebWhite,
                        )
                    }
                }

                // Segmented tabs: MEJORAS | TRAJES
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xAA091026))
                        .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ShopTabButton(
                        label = stringResource(R.string.shop_tab_upgrades),
                        icon = Icons.Default.Upgrade,
                        selected = activeTab == ShopTab.UPGRADES,
                        onClick = { onSelectTab(ShopTab.UPGRADES) },
                        modifier = Modifier.weight(1f).testTag("shop_tab_upgrades"),
                    )
                    ShopTabButton(
                        label = stringResource(R.string.shop_tab_suits),
                        icon = Icons.Default.Checkroom,
                        selected = activeTab == ShopTab.SUITS,
                        onClick = { onSelectTab(ShopTab.SUITS) },
                        modifier = Modifier.weight(1f).testTag("shop_tab_suits"),
                    )
                }

                if (activeTab == ShopTab.UPGRADES) {
                    // Upgrade rows
                    UpgradeType.entries.forEach { type ->
                        val level = hud.upgrades.levelOf(type)
                        val isMax = level >= type.maxLevel
                        val cost = type.costForNextLevel(level)
                        val canAfford = !isMax && hud.totalCoins >= cost

                        val (titleRes, descRes, icon, accent) = when (type) {
                            UpgradeType.WEB_BOOST -> Quad(
                                R.string.upgrade_web_boost,
                                R.string.upgrade_web_boost_desc,
                                Icons.Default.Upgrade,
                                SpiderRedBright,
                            )
                            UpgradeType.ZIP_SPEED -> Quad(
                                R.string.upgrade_zip_speed,
                                R.string.upgrade_zip_speed_desc,
                                Icons.Default.Bolt,
                                WebCyan,
                            )
                            UpgradeType.COIN_MAGNET -> Quad(
                                R.string.upgrade_coin_magnet,
                                R.string.upgrade_coin_magnet_desc,
                                Icons.Default.AutoAwesome,
                                GoldenAmber,
                            )
                            UpgradeType.TIME_SHIELD -> Quad(
                                R.string.upgrade_time_shield,
                                R.string.upgrade_time_shield_desc,
                                Icons.Default.Shield,
                                EmeraldBoost,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0x880B132B),
                            border = BorderStroke(1.dp, if (canAfford) accent.copy(alpha = 0.65f) else GlassBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.18f))
                                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = stringResource(titleRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WebWhite,
                                    )
                                    Text(
                                        text = stringResource(descRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        for (step in 1..type.maxLevel) {
                                            Box(
                                                modifier = Modifier
                                                    .width(16.dp)
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(if (step <= level) accent else Color(0x33FFFFFF)),
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.upgrade_level_format, level, type.maxLevel),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onPurchase(type) },
                                    enabled = canAfford,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldenAmber,
                                        contentColor = MidnightNavy,
                                        disabledContainerColor = Color(0x33FFFFFF),
                                        disabledContentColor = TextSecondary,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("buy_${type.name.lowercase()}_button"),
                                ) {
                                    if (isMax) {
                                        Text(
                                            text = stringResource(R.string.upgrade_max),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.MonetizationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "$cost",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Unlockable 3D Suits list
                    SpiderSuit.entries.forEach { suit ->
                        val unlocked = suit in hud.unlockedSuits
                        val equipped = hud.selectedSuit == suit
                        val canAfford = !unlocked && hud.totalCoins >= suit.cost
                        val accentColor = Color(
                            red = suit.emblem[0].coerceIn(0f, 1f),
                            green = suit.emblem[1].coerceIn(0f, 1f),
                            blue = suit.emblem[2].coerceIn(0f, 1f),
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (equipped) Color(0xBB19294E) else Color(0x880B132B),
                            border = BorderStroke(
                                width = if (equipped) 1.6.dp else 1.dp,
                                color = when {
                                    equipped -> GoldenAmber
                                    unlocked -> WebCyan.copy(alpha = 0.55f)
                                    canAfford -> accentColor.copy(alpha = 0.7f)
                                    else -> GlassBorder
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SuitMiniSwatch(
                                    suit = suit,
                                    modifier = Modifier.size(46.dp),
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = stringResource(suitNameRes(suit)),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WebWhite,
                                    )
                                    Text(
                                        text = stringResource(suitDescRes(suit)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    // Palette dots
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(suit.primary, suit.secondary, suit.emblem, suit.eyeColor).forEach { rgb ->
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(rgb[0], rgb[1], rgb[2]))
                                                    .border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onSelectOrBuySuit(suit) },
                                    enabled = equipped || unlocked || canAfford,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            equipped -> EmeraldBoost
                                            unlocked -> HeroBlue
                                            else -> GoldenAmber
                                        },
                                        contentColor = if (equipped || !unlocked) MidnightNavy else WebWhite,
                                        disabledContainerColor = Color(0x33FFFFFF),
                                        disabledContentColor = TextSecondary,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("suit_${suit.name.lowercase()}_button"),
                                ) {
                                    when {
                                        equipped -> {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.suit_equipped),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        unlocked -> {
                                            Text(
                                                text = stringResource(R.string.suit_equip),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Default.MonetizationOn,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${suit.cost}",
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("shop_done_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Text(
                        text = stringResource(R.string.close_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = WebWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SpiderRed else Color.Transparent,
        modifier = modifier.height(48.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) WebWhite else TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) WebWhite else TextSecondary,
            )
        }
    }
}

@Composable
private fun SuitMiniSwatch(
    suit: SpiderSuit,
    modifier: Modifier = Modifier,
) {
    val primary = Color(suit.primary[0], suit.primary[1], suit.primary[2])
    val secondary = Color(suit.secondary[0], suit.secondary[1], suit.secondary[2])
    val detail = Color(suit.detail[0], suit.detail[1], suit.detail[2])
    val eye = Color(suit.eyeColor[0], suit.eyeColor[1], suit.eyeColor[2])
    val emblem = Color(suit.emblem[0], suit.emblem[1], suit.emblem[2])

    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.46f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f

        // Outer badge ring in secondary suit color
        drawCircle(color = secondary, radius = r, center = Offset(cx, cy))
        // Inner mask in primary suit color
        drawCircle(color = primary, radius = r * 0.84f, center = Offset(cx, cy))
        // Vertical web line
        drawLine(
            color = detail,
            start = Offset(cx, cy - r * 0.82f),
            end = Offset(cx, cy + r * 0.82f),
            strokeWidth = r * 0.09f,
        )
        // Diagonal subtle web cross
        drawLine(
            color = detail.copy(alpha = 0.7f),
            start = Offset(cx - r * 0.75f, cy),
            end = Offset(cx + r * 0.75f, cy),
            strokeWidth = r * 0.07f,
        )
        // Left & right glowing angled Spider eyes
        drawLine(
            color = detail,
            start = Offset(cx - r * 0.58f, cy - r * 0.16f),
            end = Offset(cx - r * 0.16f, cy + r * 0.06f),
            strokeWidth = r * 0.34f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = eye,
            start = Offset(cx - r * 0.52f, cy - r * 0.14f),
            end = Offset(cx - r * 0.21f, cy + r * 0.03f),
            strokeWidth = r * 0.20f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = detail,
            start = Offset(cx + r * 0.58f, cy - r * 0.16f),
            end = Offset(cx + r * 0.16f, cy + r * 0.06f),
            strokeWidth = r * 0.34f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = eye,
            start = Offset(cx + r * 0.52f, cy - r * 0.14f),
            end = Offset(cx + r * 0.21f, cy + r * 0.03f),
            strokeWidth = r * 0.20f,
            cap = StrokeCap.Round,
        )
        // Tiny emblem pip on chin
        drawCircle(color = emblem, radius = r * 0.11f, center = Offset(cx, cy + r * 0.48f))
    }
}

private fun suitNameRes(suit: SpiderSuit): Int = when (suit) {
    SpiderSuit.CLASSIC -> R.string.suit_classic
    SpiderSuit.SYMBIOTE -> R.string.suit_symbiote
    SpiderSuit.STEALTH -> R.string.suit_stealth
    SpiderSuit.IRON_SPIDER -> R.string.suit_iron_spider
    SpiderSuit.SPIDER_2099 -> R.string.suit_2099
    SpiderSuit.URBAN_NOIR -> R.string.suit_urban_noir
}

private fun suitDescRes(suit: SpiderSuit): Int = when (suit) {
    SpiderSuit.CLASSIC -> R.string.suit_classic_desc
    SpiderSuit.SYMBIOTE -> R.string.suit_symbiote_desc
    SpiderSuit.STEALTH -> R.string.suit_stealth_desc
    SpiderSuit.IRON_SPIDER -> R.string.suit_iron_spider_desc
    SpiderSuit.SPIDER_2099 -> R.string.suit_2099_desc
    SpiderSuit.URBAN_NOIR -> R.string.suit_urban_noir_desc
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0x660B132B),
        border = BorderStroke(1.dp, GlassBorder),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = WebWhite,
            )
        }
    }
}
