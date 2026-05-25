package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.LudoMatchResult
import com.example.data.database.LudoRepository
import com.example.data.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class LudoViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LudoRepository

    init {
        val database = AppDatabase.getDatabase(application)
        repository = LudoRepository(database.matchResultDao())
    }

    // Game stats history
    val matchHistory: StateFlow<List<LudoMatchResult>> = repository.allItemsState()

    private fun LudoRepository.allItemsState(): StateFlow<List<LudoMatchResult>> {
        return allHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    }

    // Match Phases and general state
    private val _matchPhase = MutableStateFlow(MatchPhase.SETUP)
    val matchPhase: StateFlow<MatchPhase> = _matchPhase.asStateFlow()

    // Active players list (always 4 colors for traditional Ludo)
    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players.asStateFlow()

    // Pawns/Tokens map
    private val _tokens = MutableStateFlow<Map<LudoColor, List<Token>>>(emptyMap())
    val tokens: StateFlow<Map<LudoColor, List<Token>>> = _tokens.asStateFlow()

    // Tracking current turn color
    private val _currentTurn = MutableStateFlow(LudoColor.RED)
    val currentTurn: StateFlow<LudoColor> = _currentTurn.asStateFlow()

    // Dice rolling state
    private val _diceState = MutableStateFlow(DiceRollState())
    val diceState: StateFlow<DiceRollState> = _diceState.asStateFlow()

    // Highlight active movable tokens
    private val _movableTokens = MutableStateFlow<Set<Int>>(emptySet())
    val movableTokens: StateFlow<Set<Int>> = _movableTokens.asStateFlow()

    // Play logs for game dashboard
    private val _roundLogs = MutableStateFlow<List<String>>(listOf("Welcome to Ludo Classic! Setup your players to begin."))
    val roundLogs: StateFlow<List<String>> = _roundLogs.asStateFlow()

    // Match metadata
    private var totalMatchTurns = 0
    private var matchStartTimeMillis: Long = 0
    private var isBotTurnInProgress = false

    init {
        setupDefaultPlayers()
    }

    private fun setupDefaultPlayers() {
        _players.value = listOf(
            Player(0, "Player RED", LudoColor.RED, PlayerType.HUMAN),
            Player(1, "Bot GREEN", LudoColor.GREEN, PlayerType.BOT),
            Player(2, "Bot YELLOW", LudoColor.YELLOW, PlayerType.BOT),
            Player(3, "Bot BLUE", LudoColor.BLUE, PlayerType.BOT)
        )
        resetTokens()
    }

    private fun resetTokens() {
        _tokens.value = LudoColor.values().associateWith { color ->
            List(4) { id -> Token(id, color) }
        }
    }

    fun configurePlayer(color: LudoColor, name: String, type: PlayerType) {
        val updated = _players.value.map {
            if (it.color == color) {
                it.copy(name = name, type = type)
            } else {
                it
            }
        }
        _players.value = updated
    }

    fun startGame() {
        resetTokens()
        _matchPhase.value = MatchPhase.PLAYING
        _currentTurn.value = LudoColor.RED
        _diceState.value = DiceRollState(value = 1, isRolling = false, hasUsed = true)
        _movableTokens.value = emptySet()
        totalMatchTurns = 0
        matchStartTimeMillis = System.currentTimeMillis()
        _roundLogs.value = listOf("The match has started! It is Red's turn.")
        isBotTurnInProgress = false

        // Check if first player is BOT
        checkAndTriggerBotTurn()
    }

    fun addLog(log: String) {
        val currentList = _roundLogs.value.toMutableList()
        currentList.add(0, log) // Newest logs first
        if (currentList.size > 15) {
            currentList.removeAt(currentList.lastIndex)
        }
        _roundLogs.value = currentList
    }

    fun rollDice() {
        if (_matchPhase.value != MatchPhase.PLAYING) return
        if (_diceState.value.isRolling || !_diceState.value.hasUsed) return

        viewModelScope.launch {
            _diceState.value = _diceState.value.copy(isRolling = true)
            // Animate rolling values
            for (i in 1..6) {
                _diceState.value = _diceState.value.copy(value = Random.nextInt(1, 7))
                delay(120)
            }
            val finalValue = Random.nextInt(1, 7)
            _diceState.value = DiceRollState(value = finalValue, isRolling = false, hasUsed = false)

            totalMatchTurns++
            addLog("${getCurrentPlayerName()} rolled a $finalValue!")

            // Assess movable tokens
            calculateMovableTokens(finalValue)
        }
    }

    private fun calculateMovableTokens(diceValue: Int) {
        val activeColor = _currentTurn.value
        val playerTokens = _tokens.value[activeColor] ?: return
        val moveableIds = mutableSetOf<Int>()

        playerTokens.forEachIndexed { index, token ->
            if (canMoveToken(token, diceValue)) {
                moveableIds.add(index)
            }
        }

        _movableTokens.value = moveableIds

        // If no moves are possible, yield turn to next player
        if (moveableIds.isEmpty()) {
            addLog("No moves possible for ${getCurrentPlayerName()}!")
            viewModelScope.launch {
                delay(1500)
                advanceTurn()
            }
        } else {
            // If it is BOT turn, bot makes its selection
            val curPlayer = _players.value.firstOrNull { it.color == activeColor }
            if (curPlayer?.type == PlayerType.BOT) {
                viewModelScope.launch {
                    delay(1000)
                    makeBotMove(moveableIds, diceValue)
                }
            }
        }
    }

    private fun canMoveToken(token: Token, diceValue: Int): Boolean {
        // Base tokens need a 6 to enter the track
        if (token.step == -1) {
            return diceValue == 6
        }
        // Cannot overshoot home (step 56)
        if (token.step + diceValue > 56) {
            return false
        }
        return true
    }

    fun handleTokenClick(tokenId: Int) {
        val activeValue = _diceState.value.value
        if (_diceState.value.hasUsed || _diceState.value.isRolling) return
        if (!_movableTokens.value.contains(tokenId)) return

        val activeColor = _currentTurn.value
        val token = _tokens.value[activeColor]?.get(tokenId) ?: return

        executeTokenMove(token, activeValue)
    }

    private fun executeTokenMove(token: Token, diceValue: Int) {
        _movableTokens.value = emptySet() // Clear active list
        _diceState.value = _diceState.value.copy(hasUsed = true) // Mark dice spent

        viewModelScope.launch {
            val color = token.playerColor
            val startStep = token.step
            var endStep = startStep + diceValue

            if (startStep == -1 && diceValue == 6) {
                // Leaving base to starter cell
                endStep = 0
            }

            // Animate step-by-step
            if (startStep == -1) {
                updateTokenStep(color, token.id, 0)
                delay(150)
            } else {
                for (s in (startStep + 1)..endStep) {
                    updateTokenStep(color, token.id, s)
                    delay(150)
                }
            }

            // Process movement aftermath: landing on opponent, getting Home, etc.
            val finalStep = endStep
            val finalCoords = LudoBoardHelper.getTokenCoords(color, token.id, finalStep)
            var earnedExtraTurn = false

            // 1. Reached home?
            if (finalStep == 56) {
                addLog("Awesome! ${getCurrentPlayerName()}'s token reached Home!")
                earnedExtraTurn = true
                checkGameWinner()
            } else if (finalStep in 0..50) {
                // 2. Capture check
                val isSafe = LudoBoardHelper.safeCells.contains(finalCoords)
                if (!isSafe) {
                    val didCapture = captureOpponentsAt(color, finalCoords)
                    if (didCapture) {
                        addLog("${getCurrentPlayerName()} captured an opponent piece! Extra turn granted!")
                        earnedExtraTurn = true
                    }
                }
            }

            // 3. Rolling a 6 earns extra turn
            if (diceValue == 6 && finalStep < 56) {
                addLog("${getCurrentPlayerName()} rolled a 6 and gets an extra roll!")
                earnedExtraTurn = true
            }

            if (_matchPhase.value == MatchPhase.PLAYING) {
                if (earnedExtraTurn) {
                    // Reset roll status for current player
                    _diceState.value = DiceRollState(value = 1, isRolling = false, hasUsed = true)
                    delay(800)
                    triggerNextRollAutomatically()
                } else {
                    advanceTurn()
                }
            }
        }
    }

    private fun updateTokenStep(color: LudoColor, tokenId: Int, step: Int) {
        val currentTokens = _tokens.value.toMutableMap()
        val list = currentTokens[color]?.toMutableList() ?: return
        list[tokenId] = list[tokenId].copy(step = step)
        currentTokens[color] = list
        _tokens.value = currentTokens
    }

    private fun captureOpponentsAt(attackerColor: LudoColor, coords: GridPos): Boolean {
        var captured = false
        val currentMap = _tokens.value.toMutableMap()

        _tokens.value.forEach { (color, list) ->
            if (color != attackerColor) {
                list.forEachIndexed { index, token ->
                    if (token.step in 0..50) {
                        val opposingCoords = LudoBoardHelper.getTokenCoords(color, index, token.step)
                        if (opposingCoords == coords) {
                            // Capture! Reset opponent
                            val opponentList = currentMap[color]?.toMutableList() ?: return@forEachIndexed
                            opponentList[index] = opponentList[index].copy(step = -1)
                            currentMap[color] = opponentList
                            captured = true
                            addLog("Token #${index + 1} of ${getPlayerNameByColor(color)} cut back to base!")
                        }
                    }
                }
            }
        }

        if (captured) {
            _tokens.value = currentMap
        }
        return captured
    }

    private fun checkGameWinner() {
        _players.value.forEach { player ->
            val playerTokens = _tokens.value[player.color] ?: return@forEach
            val allFinished = playerTokens.all { it.step == 56 }
            if (allFinished && !player.isFinished) {
                // Game Over! We found our winner (first to complete all 4)
                handleMatchFinished(player)
            }
        }
    }

    private fun handleMatchFinished(winner: Player) {
        _matchPhase.value = MatchPhase.FINISHED
        addLog("GAME OVER! ${winner.name} wins the match in $totalMatchTurns turns!")

        val matchDuration = (System.currentTimeMillis() - matchStartTimeMillis) / 1000

        // Save result in Room DB
        viewModelScope.launch {
            repository.insertResult(
                LudoMatchResult(
                    winnerName = winner.name,
                    winnerColor = winner.color.name,
                    playerCount = _players.value.count(),
                    totalTurns = totalMatchTurns,
                    durationSeconds = matchDuration
                )
            )
        }
    }

    private fun advanceTurn() {
        if (_matchPhase.value != MatchPhase.PLAYING) return

        val colors = LudoColor.values()
        val currentIndex = colors.indexOf(_currentTurn.value)
        val nextIndex = (currentIndex + 1) % colors.size
        val nextColor = colors[nextIndex]

        _currentTurn.value = nextColor
        _movableTokens.value = emptySet()
        _diceState.value = DiceRollState(value = 1, isRolling = false, hasUsed = true)

        addLog("It is now ${getPlayerNameByColor(nextColor)}'s turn.")

        triggerNextRollAutomatically()
    }

    private fun triggerNextRollAutomatically() {
        checkAndTriggerBotTurn()
    }

    private fun checkAndTriggerBotTurn() {
        val curColor = _currentTurn.value
        val maybePlayer = _players.value.firstOrNull { it.color == curColor }
        if (maybePlayer?.type == PlayerType.BOT && _matchPhase.value == MatchPhase.PLAYING) {
            viewModelScope.launch {
                delay(1000)
                rollDice()
            }
        }
    }

    // Smart Local AI heuristics choice selection
    private fun makeBotMove(movableIds: Set<Int>, diceValue: Int) {
        val botColor = _currentTurn.value
        val botTokens = _tokens.value[botColor] ?: return

        var bestTokenId = -1
        var bestScore = -10000

        movableIds.forEach { id ->
            val token = botTokens[id]
            val score = evaluateMoveScore(token, diceValue)
            if (score > bestScore) {
                bestScore = score
                bestTokenId = id
            }
        }

        if (bestTokenId != -1) {
            val finalBestToken = botTokens[bestTokenId]
            executeTokenMove(finalBestToken, diceValue)
        }
    }

    private fun evaluateMoveScore(token: Token, diceValue: Int): Int {
        var score = 0
        val currentStep = token.step
        val targetStep = if (currentStep == -1) 0 else currentStep + diceValue

        // 1. Prioritize capturing opponent (+2000)
        val targetCoords = LudoBoardHelper.getTokenCoords(token.playerColor, token.id, targetStep)
        val isSafe = LudoBoardHelper.safeCells.contains(targetCoords)
        if (!isSafe && targetStep in 0..50) {
            val opponentPresent = checkOpponentAtCoords(token.playerColor, targetCoords)
            if (opponentPresent) {
                score += 2000
            }
        }

        // 2. Entering Home path (+1000)
        if (targetStep == 56) {
            score += 1500
        }

        // 3. Releasing token from Base on 6 (+800)
        if (currentStep == -1 && diceValue == 6) {
            score += 800
        }

        // 4. Moving inside safety zones (+500)
        if (isSafe) {
            score += 500
        }

        // 5. Escape danger if current token is currently threatened and can escape (+600)
        if (currentStep in 0..50) {
            val curCoords = LudoBoardHelper.getTokenCoords(token.playerColor, token.id, currentStep)
            val isCurrentlySafe = LudoBoardHelper.safeCells.contains(curCoords)
            if (!isCurrentlySafe && isUnderThreatAt(token.playerColor, curCoords)) {
                score += 600
            }
        }

        // 6. Give minor preference to tokens closer to Home (+10 * currentStep)
        if (currentStep != -1) {
            score += currentStep * 5
        }

        return score
    }

    private fun checkOpponentAtCoords(botColor: LudoColor, coords: GridPos): Boolean {
        _tokens.value.forEach { (color, list) ->
            if (color != botColor) {
                list.forEachIndexed { index, token ->
                    if (token.step in 0..50) {
                        if (LudoBoardHelper.getTokenCoords(color, index, token.step) == coords) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun isUnderThreatAt(botColor: LudoColor, coords: GridPos): Boolean {
        // Simple search: check if any opponent is within 6 cells behind this cell
        val track = LudoBoardHelper.track
        val ourIndex = track.indexOf(coords)
        if (ourIndex == -1) return false

        _tokens.value.forEach { (color, list) ->
            if (color != botColor) {
                list.forEachIndexed { index, token ->
                    if (token.step in 0..50) {
                        val oppCoords = LudoBoardHelper.getTokenCoords(color, index, token.step)
                        val oppIndex = track.indexOf(oppCoords)
                        if (oppIndex != -1) {
                            val dist = (ourIndex - oppIndex + 52) % 52
                            if (dist in 1..6) {
                                return true
                            }
                        }
                    }
                }
            }
        }
        return false
    }

    private fun getCurrentPlayerName(): String {
        return getPlayerNameByColor(_currentTurn.value)
    }

    fun getPlayerNameByColor(color: LudoColor): String {
        return _players.value.firstOrNull { it.color == color }?.name ?: color.name
    }

    fun deleteHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            addLog("Cleared all match logs.")
        }
    }

    fun resetToSetup() {
        _matchPhase.value = MatchPhase.SETUP
        resetTokens()
    }
}
