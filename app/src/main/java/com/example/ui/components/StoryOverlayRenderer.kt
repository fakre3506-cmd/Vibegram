package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoryOverlays
import com.example.ui.theme.VeloCoral
import kotlin.math.roundToInt

fun parseHexColorSafe(hex: String, fallback: Color = Color(0xFF161B26)): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex.trim()))
}.getOrDefault(fallback)

@Composable
fun StoryBackdrop(
    backgroundColorHex: String,
    modifier: Modifier = Modifier,
) {
    val base = parseHexColorSafe(backgroundColorHex, Color(0xFF161B26))
    val darker = Color(
        red = (base.red * 0.55f).coerceIn(0f, 1f),
        green = (base.green * 0.55f).coerceIn(0f, 1f),
        blue = (base.blue * 0.65f).coerceIn(0f, 1f),
        alpha = 1f,
    )
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(base, darker))
        )
    )
}

@Composable
fun StoryOverlaysLayer(
    overlays: StoryOverlays,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onMoveText: (String, Float, Float) -> Unit = { _, _, _ -> },
    onMoveSticker: (String, Float, Float) -> Unit = { _, _, _ -> },
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Freehand drawings
        if (overlays.paths.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                overlays.paths.forEach { drawPath ->
                    if (drawPath.points.size >= 2) {
                        val path = Path().apply {
                            val first = drawPath.points.first()
                            moveTo(first.xFraction * size.width, first.yFraction * size.height)
                            drawPath.points.drop(1).forEach { pt ->
                                lineTo(pt.xFraction * size.width, pt.yFraction * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = parseHexColorSafe(drawPath.colorHex, VeloCoral),
                            style = Stroke(
                                width = drawPath.strokeWidth,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    } else if (drawPath.points.size == 1) {
                        val pt = drawPath.points.first()
                        drawCircle(
                            color = parseHexColorSafe(drawPath.colorHex, VeloCoral),
                            radius = drawPath.strokeWidth / 2f,
                            center = Offset(pt.xFraction * size.width, pt.yFraction * size.height),
                        )
                    }
                }
            }
        }

        // Stickers & Emojis
        overlays.stickers.forEach { sticker ->
            val dragModifier = if (editable) {
                Modifier.pointerInput(sticker.id, widthPx, heightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val nx = (sticker.xFraction + dragAmount.x / widthPx).coerceIn(0.08f, 0.92f)
                        val ny = (sticker.yFraction + dragAmount.y / heightPx).coerceIn(0.08f, 0.92f)
                        onMoveSticker(sticker.id, nx, ny)
                    }
                }
            } else Modifier

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (sticker.xFraction * widthPx).roundToInt() - (widthPx * 0.2f).roundToInt(),
                            y = (sticker.yFraction * heightPx).roundToInt() - 40,
                        )
                    }
                    .then(dragModifier),
                contentAlignment = Alignment.Center,
            ) {
                if (sticker.kind == "EMOJI") {
                    Text(
                        text = sticker.content,
                        fontSize = (42f * sticker.scale).sp,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = parseHexColorSafe(sticker.colorHex, VeloCoral).copy(alpha = 0.92f),
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            text = sticker.content,
                            color = Color.White,
                            fontSize = (15f * sticker.scale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Text Overlays
        overlays.texts.forEach { item ->
            val dragModifier = if (editable) {
                Modifier.pointerInput(item.id, widthPx, heightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val nx = (item.xFraction + dragAmount.x / widthPx).coerceIn(0.08f, 0.92f)
                        val ny = (item.yFraction + dragAmount.y / heightPx).coerceIn(0.08f, 0.92f)
                        onMoveText(item.id, nx, ny)
                    }
                }
            } else Modifier

            val textColor = parseHexColorSafe(item.colorHex, Color.White)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (item.xFraction * widthPx).roundToInt() - (widthPx * 0.35f).roundToInt(),
                            y = (item.yFraction * heightPx).roundToInt() - 36,
                        )
                    }
                    .then(dragModifier),
                contentAlignment = Alignment.Center,
            ) {
                if (item.hasBackground) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (textColor == Color.Black) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = item.text,
                            color = textColor,
                            fontSize = item.sizeSp.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Text(
                        text = item.text,
                        color = textColor,
                        fontSize = item.sizeSp.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
