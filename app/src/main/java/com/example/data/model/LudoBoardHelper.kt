package com.example.data.model

object LudoBoardHelper {
    // 52-cell outer track coordinates
    val track = listOf(
        // Left arm, top row (going right)
        GridPos(0, 6), GridPos(1, 6), GridPos(2, 6), GridPos(3, 6), GridPos(4, 6), GridPos(5, 6),
        // Top arm, left col (going up)
        GridPos(6, 5), GridPos(6, 4), GridPos(6, 3), GridPos(6, 2), GridPos(6, 1), GridPos(6, 0),
        // Top crossing
        GridPos(7, 0),
        // Top arm, right col (going down)
        GridPos(8, 0), GridPos(8, 1), GridPos(8, 2), GridPos(8, 3), GridPos(8, 4), GridPos(8, 5),
        // Right arm, top row (going right)
        GridPos(9, 6), GridPos(10, 6), GridPos(11, 6), GridPos(12, 6), GridPos(13, 6), GridPos(14, 6),
        // Right crossing
        GridPos(14, 7),
        // Right arm, bottom row (going left)
        GridPos(14, 8), GridPos(13, 8), GridPos(12, 8), GridPos(11, 8), GridPos(10, 8), GridPos(9, 8),
        // Bottom arm, right col (going down)
        GridPos(8, 9), GridPos(8, 10), GridPos(8, 11), GridPos(8, 12), GridPos(8, 13), GridPos(8, 14),
        // Bottom crossing
        GridPos(7, 14),
        // Bottom arm, left col (going up)
        GridPos(6, 14), GridPos(6, 13), GridPos(6, 12), GridPos(6, 11), GridPos(6, 10), GridPos(6, 9),
        // Left arm, bottom row (going left)
        GridPos(5, 8), GridPos(4, 8), GridPos(3, 8), GridPos(2, 8), GridPos(1, 8), GridPos(0, 8),
        // Left crossing
        GridPos(0, 7)
    )

    // Starter indices
    fun getStartStateIndex(color: LudoColor): Int = when (color) {
        LudoColor.RED -> 1      // GridPos(1, 6)
        LudoColor.GREEN -> 14   // GridPos(8, 1)
        LudoColor.YELLOW -> 27  // GridPos(13, 8)
        LudoColor.BLUE -> 40    // GridPos(6, 13)
    }

    // Safe zone grid coordinates
    val safeCells = setOf(
        GridPos(1, 6),   // Red start
        GridPos(8, 1),   // Green start
        GridPos(13, 8),  // Yellow start
        GridPos(6, 13),  // Blue start
        GridPos(2, 8),   // Star in bottom-left arm
        GridPos(6, 2),   // Star in top-left arm
        GridPos(12, 6),  // Star in top-right arm
        GridPos(8, 12)   // Star in bottom-right arm
    )

    // Base pocket coordinates for player tokens when inside their home base
    fun getPocketPos(color: LudoColor, tokenId: Int): GridPos = when (color) {
        LudoColor.RED -> when (tokenId) {
            0 -> GridPos(1, 1)
            1 -> GridPos(4, 1)
            2 -> GridPos(1, 4)
            else -> GridPos(4, 4)
        }
        LudoColor.GREEN -> when (tokenId) {
            0 -> GridPos(10, 1)
            1 -> GridPos(13, 1)
            2 -> GridPos(10, 4)
            else -> GridPos(13, 4)
        }
        LudoColor.YELLOW -> when (tokenId) {
            0 -> GridPos(10, 10)
            1 -> GridPos(13, 10)
            2 -> GridPos(10, 12)
            else -> GridPos(13, 12)
        }
        LudoColor.BLUE -> when (tokenId) {
            0 -> GridPos(1, 10)
            1 -> GridPos(4, 10)
            2 -> GridPos(1, 12)
            else -> GridPos(4, 12)
        }
    }

    // Coordinates of token on the board
    fun getTokenCoords(color: LudoColor, tokenId: Int, step: Int): GridPos {
        if (step == -1) {
            return getPocketPos(color, tokenId)
        }
        if (step == 56) {
            // center home core
            return when (color) {
                LudoColor.RED -> GridPos(6, 7)
                LudoColor.GREEN -> GridPos(7, 6)
                LudoColor.YELLOW -> GridPos(8, 7)
                LudoColor.BLUE -> GridPos(7, 8)
            }
        }
        if (step in 0..50) {
            val startIndex = getStartStateIndex(color)
            val trackIndex = (startIndex + step) % 52
            return track[trackIndex]
        }
        // Home Path step in 51..55
        val homeStep = step - 51
        return when (color) {
            LudoColor.RED -> GridPos(1 + homeStep, 7)
            LudoColor.GREEN -> GridPos(7, 1 + homeStep)
            LudoColor.YELLOW -> GridPos(13 - homeStep, 7)
            LudoColor.BLUE -> GridPos(7, 13 - homeStep)
        }
    }
}
