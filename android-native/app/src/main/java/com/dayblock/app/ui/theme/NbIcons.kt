package com.dayblock.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class NbIconType {
    BOLT,
    SPARK,
    FLAME,
    TARGET,
    CLOCK,
    BELL,
    CALENDAR,
    NOTE,
    BLOCKS,
    CHART,
    HISTORY,
    MOOD_STEADY,
    MOOD_NEUTRAL,
    MOOD_LOW,
    REPEAT,
    UPLOAD
}

/**
 * Custom Warm Pastel Neo-Brutalist thick-stroke geometric icons matching Screenshot 2.
 */
@Composable
fun NbVectorIcon(
    type: NbIconType,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = NbColors.Ink
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.135f).coerceIn(2.2f, 5.5f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (type) {
            NbIconType.BOLT -> {
                val p = Path().apply {
                    moveTo(w * 0.58f, h * 0.08f)
                    lineTo(w * 0.22f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.40f, h * 0.92f)
                    lineTo(w * 0.78f, h * 0.46f)
                    lineTo(w * 0.52f, h * 0.46f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            NbIconType.SPARK -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.61f, h * 0.39f)
                    lineTo(w * 0.92f, h * 0.50f)
                    lineTo(w * 0.61f, h * 0.61f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.39f, h * 0.61f)
                    lineTo(w * 0.08f, h * 0.50f)
                    lineTo(w * 0.39f, h * 0.39f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            NbIconType.FLAME -> {
                val p = Path().apply {
                    moveTo(w * 0.52f, h * 0.08f)
                    cubicTo(w * 0.76f, h * 0.32f, w * 0.84f, h * 0.52f, w * 0.80f, h * 0.70f)
                    cubicTo(w * 0.76f, h * 0.86f, w * 0.64f, h * 0.92f, w * 0.50f, h * 0.92f)
                    cubicTo(w * 0.32f, h * 0.92f, w * 0.18f, h * 0.80f, w * 0.20f, h * 0.60f)
                    cubicTo(w * 0.21f, h * 0.46f, w * 0.30f, h * 0.36f, w * 0.36f, h * 0.30f)
                    cubicTo(w * 0.35f, h * 0.44f, w * 0.42f, h * 0.48f, w * 0.45f, h * 0.42f)
                    cubicTo(w * 0.44f, h * 0.28f, w * 0.47f, h * 0.16f, w * 0.52f, h * 0.08f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            NbIconType.TARGET -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
                drawLine(tint, Offset(w * 0.5f, h * 0.04f), Offset(w * 0.5f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.80f), Offset(w * 0.5f, h * 0.96f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.04f, h * 0.5f), Offset(w * 0.20f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.5f), Offset(w * 0.96f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.CLOCK -> {
                drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.26f), Offset(w * 0.5f, h * 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.68f, h * 0.62f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.BELL -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.66f)
                    lineTo(w * 0.28f, h * 0.38f)
                    cubicTo(w * 0.30f, h * 0.22f, w * 0.38f, h * 0.16f, w * 0.50f, h * 0.16f)
                    cubicTo(w * 0.62f, h * 0.16f, w * 0.70f, h * 0.22f, w * 0.72f, h * 0.38f)
                    lineTo(w * 0.76f, h * 0.66f)
                    lineTo(w * 0.84f, h * 0.74f)
                    lineTo(w * 0.16f, h * 0.74f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.42f, h * 0.86f), Offset(w * 0.58f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.CALENDAR -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.20f),
                    size = Size(w * 0.76f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.12f, h * 0.42f), Offset(w * 0.88f, h * 0.42f), strokeWidth = sw)
                drawLine(tint, Offset(w * 0.32f, h * 0.10f), Offset(w * 0.32f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.68f, h * 0.10f), Offset(w * 0.68f, h * 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.NOTE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.12f),
                    size = Size(w * 0.68f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.30f, h * 0.34f), Offset(w * 0.70f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.30f, h * 0.52f), Offset(w * 0.70f, h * 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.30f, h * 0.70f), Offset(w * 0.54f, h * 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.BLOCKS -> {
                val r = CornerRadius(w * 0.08f, w * 0.08f)
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.12f), Size(w * 0.32f, h * 0.32f), r, style = stroke)
                drawRoundRect(tint, Offset(w * 0.56f, h * 0.12f), Size(w * 0.32f, h * 0.32f), r, style = stroke)
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.56f), Size(w * 0.32f, h * 0.32f), r, style = stroke)
                drawRoundRect(tint, Offset(w * 0.56f, h * 0.56f), Size(w * 0.32f, h * 0.32f), r, style = stroke)
            }

            NbIconType.CHART -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.84f), Offset(w * 0.22f, h * 0.50f), strokeWidth = sw * 1.25f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.84f), Offset(w * 0.50f, h * 0.20f), strokeWidth = sw * 1.25f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.78f, h * 0.84f), Offset(w * 0.78f, h * 0.38f), strokeWidth = sw * 1.25f, cap = StrokeCap.Round)
            }

            NbIconType.HISTORY -> {
                drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.52f, h * 0.52f), style = stroke)
                drawLine(tint, Offset(w * 0.52f, h * 0.34f), Offset(w * 0.52f, h * 0.54f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.52f, h * 0.54f), Offset(w * 0.66f, h * 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.MOOD_STEADY -> {
                drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.36f, h * 0.42f))
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.64f, h * 0.42f))
                val smile = Path().apply {
                    moveTo(w * 0.34f, h * 0.62f)
                    cubicTo(w * 0.42f, h * 0.74f, w * 0.58f, h * 0.74f, w * 0.66f, h * 0.62f)
                }
                drawPath(smile, color = tint, style = stroke)
            }

            NbIconType.MOOD_NEUTRAL -> {
                drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.36f, h * 0.42f))
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.64f, h * 0.42f))
                drawLine(tint, Offset(w * 0.35f, h * 0.64f), Offset(w * 0.65f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.MOOD_LOW -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.28f),
                    size = Size(w * 0.68f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.86f, h * 0.42f), Offset(w * 0.86f, h * 0.58f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.40f), Offset(w * 0.26f, h * 0.60f), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
            }

            NbIconType.REPEAT -> {
                drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawLine(tint, Offset(w * 0.68f, h * 0.16f), Offset(w * 0.84f, h * 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            NbIconType.UPLOAD -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.78f), Offset(w * 0.50f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.28f, h * 0.40f), Offset(w * 0.50f, h * 0.18f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.72f, h * 0.40f), Offset(w * 0.50f, h * 0.18f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
    }
}
