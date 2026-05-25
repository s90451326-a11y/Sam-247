package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.LudoMatchResult
import com.example.data.model.*
import com.example.ui.components.LudoBoard
import com.example.ui.viewmodel.LudoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LudoGameScreen(
    viewModel: LudoViewModel,
    modifier: Modifier = Modifier
) {
    val matchPhase by viewModel.matchPhase.collectAsStateWithLifecycle()
    val players by viewModel.players.collectAsStateWithLifecycle()
    val tokens by viewModel.tokens.collectAsStateWithLifecycle()
    val currentTurn by viewModel.currentTurn.collectAsStateWithLifecycle()
    val diceState by viewModel.diceState.collectAsStateWithLifecycle()
    val movableTokens by viewModel.movableTokens.collectAsStateWithLifecycle()
    val roundLogs by viewModel.roundLogs.collectAsStateWithLifecycle()
    val matchHistory by viewModel.matchHistory.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0 = Play, 1 = Config, 2 = Logs/Stats

    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Dice Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LUDO CLASSIC",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            )
        }
    ) { innerPadding ->
        if (isTablet) {
            // Dual-Pane Tablet Layout (Canvas Board on left, controllers + historical items on right)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Left side: Traditional Ludo Board
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (matchPhase == MatchPhase.SETUP) {
                        SetupCard(
                            players = players,
                            onPlayerConfig = { col, name, type -> viewModel.configurePlayer(col, name, type) },
                            onStartGame = { viewModel.startGame() }
                        )
                    } else {
                        PlayScreenLeftPane(
                            tokens = tokens,
                            currentTurn = currentTurn,
                            movableTokens = movableTokens,
                            diceState = diceState,
                            onTokenClick = { id -> viewModel.handleTokenClick(id) },
                            onRollClick = { viewModel.rollDice() },
                            currentPlayerName = viewModel.getPlayerNameByColor(currentTurn)
                        )
                    }
                }

                Divider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Right side: Match Console logs, Custom configurations, Persistent Highscore statistics
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TabRow(
                        selectedTabIndex = if (matchPhase == MatchPhase.SETUP) 1 else activeTab,
                        containerColor = Color.Transparent
                    ) {
                        Tab(
                            selected = (matchPhase == MatchPhase.PLAYING && activeTab == 0),
                            onClick = { if (matchPhase != MatchPhase.SETUP) activeTab = 0 },
                            text = { Text("CONSOLE") }
                        )
                        Tab(
                            selected = (matchPhase == MatchPhase.SETUP || activeTab == 1),
                            onClick = { activeTab = 1 },
                            text = { Text("SETUP") }
                        )
                        Tab(
                            selected = (activeTab == 2),
                            onClick = { activeTab = 2 },
                            text = { Text("HISTORY") }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            (matchPhase == MatchPhase.SETUP || activeTab == 1) -> {
                                SetupTabContent(
                                    players = players,
                                    onPlayerConfig = { col, name, type -> viewModel.configurePlayer(col, name, type) },
                                    isGamePlaying = matchPhase == MatchPhase.PLAYING,
                                    onStartGame = { viewModel.startGame() },
                                    onResetGame = { viewModel.resetToSetup() }
                                )
                            }
                            (activeTab == 0) -> {
                                ConsoleTabContent(
                                    roundLogs = roundLogs,
                                    matchPhase = matchPhase,
                                    players = players,
                                    tokens = tokens,
                                    viewModel = viewModel
                                )
                            }
                            else -> {
                                HistoryTabContent(
                                    matchHistory = matchHistory,
                                    onClearHistory = { viewModel.deleteHistory() }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Standard Portrait Smartphone layout (Toggle tabs for screen division)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Interactive tabs matching Material guidelines
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                        text = { Text("Play", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_play")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        text = { Text("Setup", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_setup")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Default.Info, contentDescription = null) },
                        text = { Text("History", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_history")
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            // PLAY Tab
                            if (matchPhase == MatchPhase.SETUP) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = null,
                                                modifier = Modifier.size(48.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "Configure Game First",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "Tap the 'Setup' tab at the top to configure players and start your Ludo local match!",
                                                textAlign = TextAlign.Center,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Button(
                                                onClick = { activeTab = 1 },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Go to Setup")
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Turn Header Banner
                                    TurnHeaderCard(
                                        currentTurn = currentTurn,
                                        currentPlayerName = viewModel.getPlayerNameByColor(currentTurn),
                                        diceState = diceState
                                    )

                                    // Ludo Board Game Component
                                    LudoBoard(
                                        tokens = tokens,
                                        currentTurn = currentTurn,
                                        movableTokens = movableTokens,
                                        onTokenClick = { id -> viewModel.handleTokenClick(id) },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Controller Widgets Frame (Dice roller & console)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Dynamic Dice rolling pile
                                        LudoDiceRoller(
                                            diceState = diceState,
                                            activeColor = currentTurn,
                                            onRoll = onRollClick@{
                                                if (diceState.isRolling || !diceState.hasUsed) return@onRollClick
                                                viewModel.rollDice()
                                            }
                                        )

                                        Spacer(modifier = Modifier.width(16.dp))

                                        // Console Logs Mini Board
                                        Card(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(96.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                            ),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                        ) {
                                            LazyColumn(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                items(roundLogs) { log ->
                                                    Text(
                                                        text = log,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        color = if (log.contains("wins") || log.contains("wins")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (matchPhase == MatchPhase.FINISHED) {
                                        Button(
                                            onClick = { viewModel.resetToSetup(); activeTab = 1 },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Setup New Match")
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            // SETUP Tab
                            SetupTabContent(
                                players = players,
                                onPlayerConfig = { col, name, type -> viewModel.configurePlayer(col, name, type) },
                                isGamePlaying = matchPhase == MatchPhase.PLAYING,
                                onStartGame = { viewModel.startGame(); activeTab = 0 },
                                onResetGame = { viewModel.resetToSetup() }
                            )
                        }

                        2 -> {
                            // HISTORY Tab
                            HistoryTabContent(
                                matchHistory = matchHistory,
                                onClearHistory = { viewModel.deleteHistory() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TurnHeaderCard(
    currentTurn: LudoColor,
    currentPlayerName: String,
    diceState: DiceRollState
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = currentTurn.lightComposeColor
        ),
        border = BorderStroke(1.5.dp, currentTurn.composeColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(currentTurn.composeColor)
                        .border(1.dp, Color.White, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ACTIVE TURN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = currentTurn.darkComposeColor,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = currentPlayerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black
                    )
                }
            }

            // Dice prompt instruction
            val instruction = when {
                diceState.isRolling -> "Rolling Dice..."
                diceState.hasUsed -> "ROLL THE DICE!"
                else -> "TAP TOKEN TO MOVE"
            }
            Text(
                text = instruction,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = currentTurn.darkComposeColor
            )
        }
    }
}

@Composable
fun PlayScreenLeftPane(
    tokens: Map<LudoColor, List<Token>>,
    currentTurn: LudoColor,
    movableTokens: Set<Int>,
    diceState: DiceRollState,
    onTokenClick: (Int) -> Unit,
    onRollClick: () -> Unit,
    currentPlayerName: String
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TurnHeaderCard(currentTurn, currentPlayerName, diceState)
        Spacer(modifier = Modifier.height(16.dp))
        LudoBoard(
            tokens = tokens,
            currentTurn = currentTurn,
            movableTokens = movableTokens,
            onTokenClick = onTokenClick,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LudoDiceRoller(
                diceState = diceState,
                activeColor = currentTurn,
                onRoll = onRollClick
            )
        }
    }
}

@Composable
fun LudoDiceRoller(
    diceState: DiceRollState,
    activeColor: LudoColor,
    onRoll: () -> Unit
) {
    val enabled = !diceState.isRolling && diceState.hasUsed

    // Dice wiggle rotation animation
    val transition = rememberInfiniteTransition(label = "diceWiggle")
    val angleRotation by transition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(250, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "diceWiggleAng"
    )

    val scaleValue by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dicePulse"
    )

    Box(
        modifier = Modifier
            .testTag("dice_roller_container")
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Card(
                modifier = Modifier
                    .size(80.dp)
                    .scale(if (enabled) scaleValue else 1.0f)
                    .rotate(if (diceState.isRolling) angleRotation * 3f else if (enabled) angleRotation else 0f)
                    .shadow(elevation = if (enabled) 8.dp else 2.dp, shape = RoundedCornerShape(16.dp))
                    .clickable(enabled = enabled, onClick = onRoll),
                colors = CardDefaults.cardColors(
                    containerColor = if (enabled) activeColor.composeColor else activeColor.lightComposeColor
                ),
                border = BorderStroke(2.dp, activeColor.darkComposeColor)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (diceState.isRolling) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                    } else {
                        DiceFace(value = diceState.value, dotColor = if (enabled) Color.White else activeColor.darkComposeColor)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (enabled) "ROLL!" else "Rolled: ${diceState.value}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = activeColor.darkComposeColor
            )
        }
    }
}

@Composable
fun DiceFace(value: Int, dotColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        val density = 3
        // Draw real custom pips/dots based on the value 1-6
        when (value) {
            1 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DiceDot(dotColor)
                }
            }
            2 -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) { DiceDot(dotColor) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { DiceDot(dotColor) }
                }
            }
            3 -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.align(Alignment.TopStart)) { DiceDot(dotColor) }
                    Box(modifier = Modifier.align(Alignment.Center)) { DiceDot(dotColor) }
                    Box(modifier = Modifier.align(Alignment.BottomEnd)) { DiceDot(dotColor) }
                }
            }
            4 -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                    }
                }
            }
            5 -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DiceDot(dotColor)
                            DiceDot(dotColor)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DiceDot(dotColor)
                            DiceDot(dotColor)
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.Center)) { DiceDot(dotColor) }
                }
            }
            6 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                    }
                    Column(modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                        DiceDot(dotColor)
                    }
                }
            }
        }
    }
}

@Composable
fun DiceDot(color: Color) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.5.dp, Color.Black.copy(alpha = 0.2f), CircleShape)
    )
}

@Composable
fun SetupCard(
    players: List<Player>,
    onPlayerConfig: (LudoColor, String, PlayerType) -> Unit,
    onStartGame: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "MATCH CONFIGURATION",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary
            )

            players.forEach { player ->
                PlayerSetupRow(player, onPlayerConfig)
                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }

            Button(
                onClick = onStartGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_game_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("START MATCH", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
fun SetupTabContent(
    players: List<Player>,
    onPlayerConfig: (LudoColor, String, PlayerType) -> Unit,
    isGamePlaying: Boolean,
    onStartGame: () -> Unit,
    onResetGame: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "How to Play Ludo Offline",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "1. Configure each color as standard HUMAN or intelligent local BOT.\n" +
                                "2. Roll dice. Roll 6 to move a token out of Base.\n" +
                                "3. Turn-based: extra turns are granted by rolling 6, capturing opponent, or reaching home.\n" +
                                "4. Star paths are safe shields - no capture can happen there!\n" +
                                "5. First player to get all 4 tokens Home wins!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SetupCard(players, onPlayerConfig, onStartGame)
        }

        if (isGamePlaying) {
            item {
                OutlinedButton(
                    onClick = onResetGame,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RESET CURRENT MATCH")
                }
            }
        }
    }
}

@Composable
fun PlayerSetupRow(
    player: Player,
    onPlayerConfig: (LudoColor, String, PlayerType) -> Unit
) {
    var nameInput by remember(player.name) { mutableStateOf(player.name) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(player.color.composeColor)
                .border(1.5.dp, Color.White, CircleShape)
        )

        OutlinedTextField(
            value = nameInput,
            onValueChange = {
                nameInput = it
                onPlayerConfig(player.color, it, player.type)
            },
            label = { Text("Player Name") },
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .testTag("player_name_${player.color.name}"),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = player.color.composeColor,
                focusedLabelColor = player.color.composeColor
            )
        )

        // Type Segment selection (Human vs Bot)
        Row(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .height(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(
                        if (player.type == PlayerType.HUMAN) player.color.composeColor else Color.Transparent
                    )
                    .clickable { onPlayerConfig(player.color, nameInput, PlayerType.HUMAN) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "HUMAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (player.type == PlayerType.HUMAN) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(
                        if (player.type == PlayerType.BOT) player.color.composeColor else Color.Transparent
                    )
                    .clickable { onPlayerConfig(player.color, nameInput, PlayerType.BOT) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "BOT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (player.type == PlayerType.BOT) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ConsoleTabContent(
    roundLogs: List<String>,
    matchPhase: MatchPhase,
    players: List<Player>,
    tokens: Map<LudoColor, List<Token>>,
    viewModel: LudoViewModel
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Simple Token Summary
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "PASSPORTS (HOME SHUTTLE STATUS)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                players.forEach { player ->
                    val colorTokens = tokens[player.color] ?: emptyList()
                    val homeCount = colorTokens.count { it.step == 56 }
                    val baseCount = colorTokens.count { it.step == -1 }
                    val activeCount = colorTokens.size - homeCount - baseCount

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(player.color.composeColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(player.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = "Base: $baseCount | Track: $activeCount | Home: $homeCount/4",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Full Interactive Log column
        Text(
            text = "LIVE SESSION EVENTS LOG",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(roundLogs) { log ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = log,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (log.contains("wins")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryTabContent(
    matchHistory: List<LudoMatchResult>,
    onClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MATCH RECORDS HISTORY",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            if (matchHistory.isNotEmpty()) {
                TextButton(
                    onClick = onClearHistory,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear All")
                }
            }
        }

        if (matchHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = "History is Empty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "After you finish a Ludo match, wins, durations, and counts will be permanently saved in the local Room DB database and displayed here.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(matchHistory) { result ->
                    HistoryResultCard(result)
                }
            }
        }
    }
}

@Composable
fun HistoryResultCard(result: LudoMatchResult) {
    val winnerColorEnum = remember(result.winnerColor) {
        runCatching { LudoColor.valueOf(result.winnerColor) }.getOrDefault(LudoColor.RED)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, winnerColorEnum.composeColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(winnerColorEnum.composeColor)
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = result.winnerName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val dateFormatted = DateFormat.format("MMM dd, yyyy - hh:mm a", result.timestamp)
                    Text(
                        text = dateFormatted.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${result.totalTurns} turns",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val m = result.durationSeconds / 60
                val s = result.durationSeconds % 60
                Text(
                    text = String.format("%02d:%02d duration", m, s),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
