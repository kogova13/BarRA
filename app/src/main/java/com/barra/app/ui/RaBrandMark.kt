package com.barra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun RaBrandMark(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
        Canvas(modifier = Modifier.size(28.dp)) {
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color = tint, style = stroke)

            val center = Offset(size.width * 0.52f, size.height * 0.32f)
            drawCircle(color = tint, radius = 2.1.dp.toPx(), center = center)

            drawLine(
                color = tint,
                start = Offset(size.width * 0.52f, size.height * 0.39f),
                end = Offset(size.width * 0.44f, size.height * 0.58f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(size.width * 0.44f, size.height * 0.58f),
                end = Offset(size.width * 0.34f, size.height * 0.78f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(size.width * 0.45f, size.height * 0.53f),
                end = Offset(size.width * 0.66f, size.height * 0.64f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(size.width * 0.66f, size.height * 0.64f),
                end = Offset(size.width * 0.74f, size.height * 0.30f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )

            val rope = Path().apply {
                moveTo(size.width * 0.77f, size.height * 0.12f)
                cubicTo(
                    size.width * 0.80f,
                    size.height * 0.18f,
                    size.width * 0.77f,
                    size.height * 0.25f,
                    size.width * 0.74f,
                    size.height * 0.30f,
                )
            }
            drawPath(rope, color = tint, style = stroke)
        }
    }
}
