package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class LudoColor {
    RED, GREEN, YELLOW, BLUE;

    val composeColor: Color
        get() = when (this) {
            RED -> Color(0xFFEF5350)
            GREEN -> Color(0xFF66BB6A)
            YELLOW -> Color(0xFFFFCA28)
            BLUE -> Color(0xFF42A5F5)
        }

    val darkComposeColor: Color
        get() = when (this) {
            RED -> Color(0xFFC62828)
            GREEN -> Color(0xFF2E7D32)
            YELLOW -> Color(0xFFF9A825)
            BLUE -> Color(0xFF1565C0)
        }

    val lightComposeColor: Color
        get() = when (this) {
            RED -> Color(0xFFFFEBEE)
            GREEN -> Color(0xFFE8F5E9)
            YELLOW -> Color(0xFFFFFDE7)
            BLUE -> Color(0xFFE3F2FD)
        }
}

enum class PlayerType {
    HUMAN, BOT
}

data class GridPos(val x: Int, val y: Int)

data class Player(
    val id: Int,
    val name: String,
    val color: LudoColor,
    val type: PlayerType,
    val isFinished: Boolean = false
)

data class Token(
    val id: Int,
    val playerColor: LudoColor,
    val step: Int = -1 // -1 = Base, 0..55 = Path, 56 = Home
)

enum class MatchPhase {
    SETUP, PLAYING, FINISHED
}

data class DiceRollState(
    val value: Int = 1,
    val isRolling: Boolean = false,
    val hasUsed: Boolean = true
)
