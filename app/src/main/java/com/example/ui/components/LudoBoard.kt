package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.GridPos
import com.example.data.model.LudoBoardHelper
import com.example.data.model.LudoColor
import com.example.data.model.Token
import kotlin.math.min

@Composable
fun LudoBoard(
    tokens: Map<LudoColor, List<Token>>,
    currentTurn: LudoColor,
    movableTokens: Set<Int>,
    onTokenClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        val boardSizeDp = min(maxWidth.value, maxHeight.value).dp
        val boardSizePx = with(LocalDensity.current) { boardSizeDp.toPx() }
        val cellSizePx = boardSizePx / 15f
        val cellSizeDp = boardSizeDp / 15f

        // Theme colors
        val gridLineColor = Color(0xFF616161)
        val defaultCellBg = Color(0xFFFAFAFA)

        // Infinite transition for pulsing glowing tokens
        val infiniteTransition = rememberInfiniteTransition(label = "pulsing")
        val breathAlpha by infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pawnGlow"
        )

        // 1. Draw the actual Ludo Board Canvas
        Canvas(
            modifier = Modifier
                .size(boardSizeDp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(12.dp))
        ) {
            // A. Draw all track cells (15 x 15 grid)
            for (x in 0..14) {
                for (y in 0..14) {
                    val rectSize = Size(cellSizePx, cellSizePx)
                    val rectOffset = Offset(x * cellSizePx, y * cellSizePx)

                    // Decide cell color
                    var cellColor = defaultCellBg
                    var useBorder = true

                    when {
                        // Corner Bases - fill them later as complete blocks
                        (x in 0..5 && y in 0..5) ||
                        (x in 9..14 && y in 0..5) ||
                        (x in 9..14 && y in 9..14) ||
                        (x in 0..5 && y in 9..14) -> {
                            useBorder = false
                        }
                        // Middle center court (Home zone)
                        (x in 6..8 && y in 6..8) -> {
                            useBorder = false
                        }
                        // Red Start Cell & Home Path
                        (x == 1 && y == 6) -> cellColor = LudoColor.RED.composeColor
                        (x in 1..5 && y == 7) -> cellColor = LudoColor.RED.composeColor
                        // Green Start Cell & Home Path
                        (x == 8 && y == 1) -> cellColor = LudoColor.GREEN.composeColor
                        (x == 7 && y in 1..5) -> cellColor = LudoColor.GREEN.composeColor
                        // Yellow Start Cell & Home Path
                        (x == 13 && y == 8) -> cellColor = LudoColor.YELLOW.composeColor
                        (x in 9..13 && y == 7) -> cellColor = LudoColor.YELLOW.composeColor
                        // Blue Start Cell & Home Path
                        (x == 6 && y == 13) -> cellColor = LudoColor.BLUE.composeColor
                        (x == 7 && y in 9..13) -> cellColor = LudoColor.BLUE.composeColor

                        // Other Star/Safe Cells
                        (x == 2 && y == 8) -> cellColor = LudoColor.BLUE.lightComposeColor
                        (x == 6 && y == 2) -> cellColor = LudoColor.RED.lightComposeColor
                        (x == 12 && y == 6) -> cellColor = LudoColor.GREEN.lightComposeColor
                        (x == 8 && y == 12) -> cellColor = LudoColor.YELLOW.lightComposeColor
                    }

                    if (useBorder) {
                        drawRect(
                            color = cellColor,
                            topLeft = rectOffset,
                            size = rectSize
                        )
                        drawRect(
                            color = gridLineColor,
                            topLeft = rectOffset,
                            size = rectSize,
                            style = Stroke(width = 0.8f)
                        )
                    }
                }
            }

            // B. Draw Corner Bases
            drawLudoBase(0, 0, LudoColor.RED, cellSizePx)
            drawLudoBase(9, 0, LudoColor.GREEN, cellSizePx)
            drawLudoBase(9, 9, LudoColor.YELLOW, cellSizePx)
            drawLudoBase(0, 9, LudoColor.BLUE, cellSizePx)

            // C. Draw Safe Stars in Safe cells (GridPos helper index stars)
            drawSafeStar(2, 8, LudoColor.BLUE.composeColor, cellSizePx)
            drawSafeStar(6, 2, LudoColor.RED.composeColor, cellSizePx)
            drawSafeStar(12, 6, LudoColor.GREEN.composeColor, cellSizePx)
            drawSafeStar(8, 12, LudoColor.YELLOW.composeColor, cellSizePx)

            // D. Draw center court triangles
            drawCenterSection(cellSizePx)
        }

        // 2. Compute overlapping offsets of tokens and Overlay clickable pawns
        val cellToTokensMap = remember(tokens) {
            val map = mutableMapOf<GridPos, MutableList<Pair<LudoColor, Int>>>()
            tokens.forEach { (color, list) ->
                list.forEachIndexed { tokenIdx, token ->
                    val coords = LudoBoardHelper.getTokenCoords(color, tokenIdx, token.step)
                    map.getOrPut(coords) { mutableListOf() }.add(color to tokenIdx)
                }
            }
            map
        }

        // 3. Render each Token based on overlay location calculations
        cellToTokensMap.forEach { (coords, occupyingTokens) ->
            val totalOnCell = occupyingTokens.size
            occupyingTokens.forEachIndexed { rank, (color, tokenIndex) ->
                // Visual offsets for overlapping tokens
                val (offsetX, offsetY) = getTokenVisualOffset(rank, totalOnCell, cellSizeDp)

                val leftOffset = cellSizeDp * coords.x + offsetX
                val topOffset = cellSizeDp * coords.y + offsetY

                val isMovable = (color == currentTurn && movableTokens.contains(tokenIndex))

                Box(
                    modifier = Modifier
                        .offset(x = leftOffset, y = topOffset)
                        .size(cellSizeDp)
                        .wrapContentSize(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    val tokenSize = cellSizeDp * if (totalOnCell > 1) 0.58f else 0.76f

                    // Pawn Widget
                    Box(
                        modifier = Modifier
                            .size(tokenSize)
                            .shadow(
                                elevation = if (isMovable) 6.dp else 2.dp,
                                shape = CircleShape,
                                clip = false
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.White,
                                        color.composeColor
                                    ),
                                    radius = with(LocalDensity.current) { (tokenSize / 2).toPx() }
                                )
                            )
                            .border(
                                width = if (isMovable) 2.5.dp else 1.5.dp,
                                color = if (isMovable) Color.White else Color(0x99000000),
                                shape = CircleShape
                            )
                            .border(
                                width = if (isMovable) 1.dp else 0.dp,
                                color = if (isMovable) color.darkComposeColor else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable(
                                enabled = isMovable,
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                onTokenClick(tokenIndex)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Dynamic pulse ring glow for active playable tokens
                        if (isMovable) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = 3.dp,
                                        color = Color.White.copy(alpha = breathAlpha),
                                        shape = CircleShape
                                    )
                            )
                        }

                        // Concentric visual center ring matching vintage ludo plastic pawns
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.4f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.6f))
                                .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape)
                        )
                    }
                }
            }
        }
    }
}

// Draw corner home bases beautifully
private fun DrawScope.drawLudoBase(
    startX: Int,
    startY: Int,
    color: LudoColor,
    cellSizePx: Float
) {
    val pxSize = cellSizePx * 6f
    val baseOffset = Offset(startX * cellSizePx, startY * cellSizePx)

    // Base Main Enclosure Background
    drawRoundRect(
        color = color.lightComposeColor,
        topLeft = baseOffset,
        size = Size(pxSize, pxSize),
        cornerRadius = CornerRadius(16f, 16f)
    )

    // Vibrant Base Accent Border Outline
    drawRoundRect(
        color = color.composeColor,
        topLeft = baseOffset + Offset(6f, 6f),
        size = Size(pxSize - 12f, pxSize - 12f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 5f)
    )

    // Draw 4 inner Base Pocket slots (piles where tokens reside)
    val pocketCoords = listOf(
        Offset(startX + 1.5f, startY + 1.5f),
        Offset(startX + 4.5f, startY + 1.5f),
        Offset(startX + 1.5f, startY + 4.5f),
        Offset(startX + 4.5f, startY + 4.5f)
    )

    pocketCoords.forEach { cOffset ->
        val center = Offset(cOffset.x * cellSizePx, cOffset.y * cellSizePx)
        val pocketRad = cellSizePx * 0.7f

        // Outer white glowing well
        drawCircle(
            color = Color.White,
            radius = pocketRad,
            center = center
        )
        drawCircle(
            color = color.composeColor.copy(alpha = 0.8f),
            radius = pocketRad,
            center = center,
            style = Stroke(width = 3f)
        )
        // Inner depth circle
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.composeColor, color.darkComposeColor),
                center = center,
                radius = pocketRad * 0.6f
            ),
            radius = pocketRad * 0.6f,
            center = center
        )
    }
}

// Canvas Star utility drawing for Ludo Safe zones
private fun DrawScope.drawSafeStar(cx: Int, cy: Int, color: Color, cellSizePx: Float) {
    val center = Offset(cx * cellSizePx + cellSizePx / 2, cy * cellSizePx + cellSizePx / 2)
    val outerRadius = cellSizePx * 0.38f
    val innerRadius = cellSizePx * 0.16f

    val path = Path()
    var angle = -Math.PI / 2
    val step = Math.PI / 5

    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + r * Math.cos(angle)
        val y = center.y + r * Math.sin(angle)
        if (i == 0) {
            path.moveTo(x.toFloat(), y.toFloat())
        } else {
            path.lineTo(x.toFloat(), y.toFloat())
        }
        angle += step
    }
    path.close()

    drawPath(path, color)
    drawPath(path, Color.White.copy(alpha = 0.8f), style = Stroke(width = 1.5f))
}

// Center Courtyard triangles layout drawing
private fun DrawScope.drawCenterSection(cellSizePx: Float) {
    val startX = 6 * cellSizePx
    val endX = 9 * cellSizePx
    val startY = 6 * cellSizePx
    val endY = 9 * cellSizePx
    val mid = Offset(7.5f * cellSizePx, 7.5f * cellSizePx)

    // Red Center Triangle (Left to center)
    drawTriangle(
        p1 = Offset(startX, startY),
        p2 = Offset(startX, endY),
        p3 = mid,
        color = LudoColor.RED.composeColor
    )

    // Green Center Triangle (Top to center)
    drawTriangle(
        p1 = Offset(startX, startY),
        p2 = Offset(endX, startY),
        p3 = mid,
        color = LudoColor.GREEN.composeColor
    )

    // Yellow Center Triangle (Right to center)
    drawTriangle(
        p1 = Offset(endX, startY),
        p2 = Offset(endX, endY),
        p3 = mid,
        color = LudoColor.YELLOW.composeColor
    )

    // Blue Center Triangle (Bottom to center)
    drawTriangle(
        p1 = Offset(startX, endY),
        p2 = Offset(endX, endY),
        p3 = mid,
        color = LudoColor.BLUE.composeColor
    )

    // Intersecting division borders
    drawLine(Color(0xFF424242), Offset(startX, startY), Offset(endX, endY), strokeWidth = 1.5f)
    drawLine(Color(0xFF424242), Offset(endX, startY), Offset(startX, endY), strokeWidth = 1.5f)

    // Center gold crown ring outline
    drawCircle(
        color = Color.White,
        radius = cellSizePx * 0.38f,
        center = mid,
        style = Stroke(width = 3f)
    )
    drawCircle(
        color = Color(0xFFFFD54F),
        radius = cellSizePx * 0.16f,
        center = mid
    )
}

// Draw basic filled polygon on canvas
private fun DrawScope.drawTriangle(p1: Offset, p2: Offset, p3: Offset, color: Color) {
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, color)
    drawPath(path, Color(0xFF424242), style = Stroke(width = 1.5f))
}

// Compute staggered offset when multiple pawns sit on the same track cell
private fun getTokenVisualOffset(rank: Int, total: Int, cellSize: Dp): Pair<Dp, Dp> {
    if (total <= 1) return Pair(0.dp, 0.dp)

    val half = cellSize / 4
    return when (total) {
        2 -> {
            if (rank == 0) Pair(-half, -half) else Pair(half, half)
        }
        3 -> {
            when (rank) {
                0 -> Pair(0.dp, -half)
                1 -> Pair(-half, half)
                else -> Pair(half, half)
            }
        }
        else -> { // 4 or more
            when (rank) {
                0 -> Pair(-half, -half)
                1 -> Pair(half, -half)
                2 -> Pair(-half, half)
                else -> Pair(half, half)
            }
        }
    }
}
