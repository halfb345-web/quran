package com.jalil.quran.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Clear gold frame + slight zoom on the focused element (remote-control navigation). */
fun Modifier.focusFrame(shape: Shape, highlighted: Boolean = false): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "focusScale")
    this
        .onFocusChanged { focused = it.isFocused }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .border(
            width = when {
                focused -> 3.dp
                highlighted -> 2.dp
                else -> 1.dp
            },
            color = when {
                focused -> QGoldBright
                highlighted -> QGold
                else -> QGold.copy(alpha = 0.22f)
            },
            shape = shape,
        )
}

/** Eight-pointed star (two overlapping squares) – the Rub el Hizb motif. */
fun DrawScope.drawStar8(center: Offset, radius: Float, color: Color, strokeWidth: Float = 0f) {
    val path = Path()
    val inner = radius * 0.7654f
    for (i in 0 until 16) {
        val angle = -PI / 2 + i * PI / 8
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + r * cos(angle).toFloat()
        val y = center.y + r * sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    if (strokeWidth > 0f) drawPath(path, color, style = Stroke(width = strokeWidth))
    else drawPath(path, color)
}

@Composable
fun StarBadge(number: Int, badgeSize: Dp) {
    Box(Modifier.size(badgeSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f * 0.96f
            drawStar8(center, r, QGold.copy(alpha = 0.16f))
            drawStar8(center, r, QGold, strokeWidth = 2.dp.toPx())
        }
        Text(
            text = number.toString(),
            color = QGold,
            fontWeight = FontWeight.Bold,
            fontSize = (badgeSize.value * 0.30f).sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun OrnamentLine(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth(0.8f).height(22.dp)) {
        val cy = size.height / 2
        val cx = size.width / 2
        val line = Brush.horizontalGradient(listOf(Color.Transparent, QGold, Color.Transparent))
        drawLine(line, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.5.dp.toPx())
        drawStar8(Offset(cx, cy), size.height / 2, QBlack)
        drawStar8(Offset(cx, cy), size.height / 2, QGold, strokeWidth = 1.5.dp.toPx())
        val small = size.height / 4
        listOf(0.2f, 0.35f, 0.65f, 0.8f).forEach { f ->
            drawStar8(Offset(size.width * f, cy), small, QGold.copy(alpha = 0.8f))
        }
    }
}

/** Very faint geometric star pattern behind everything. */
@Composable
fun PatternBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val step = 150.dp.toPx()
        val r = 26.dp.toPx()
        val stroke = 1.dp.toPx()
        var y = step / 2
        var row = 0
        while (y < size.height + step) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width + step) {
                drawStar8(Offset(x, y), r, QGold.copy(alpha = 0.05f), strokeWidth = stroke)
                x += step
            }
            y += step * 0.75f
            row++
        }
    }
}

@Composable
fun GoldButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .focusFrame(shape)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(QGold, QGoldDark)))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = if (isTv) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = QBlack, modifier = Modifier.size(if (isTv) 28.dp else 22.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = QBlack, fontWeight = FontWeight.Bold, fontSize = if (isTv) 20.sp else 16.sp)
    }
}

@Composable
fun ControlButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    active: Boolean = true,
) {
    val isTv = LocalIsTv.current
    val size = when {
        primary && isTv -> 84.dp
        primary -> 64.dp
        isTv -> 64.dp
        else -> 46.dp
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .focusFrame(CircleShape, highlighted = primary)
                .clip(CircleShape)
                .background(if (primary) QGold else QCard)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = when {
                    primary -> QBlack
                    active -> QGold
                    else -> QGold.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(size * 0.55f),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (active) QGoldLight else QMuted, fontSize = if (isTv) 14.sp else 11.sp, maxLines = 1)
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "--:--"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatSize(bytes: Long): String =
    if (bytes <= 0) "" else String.format(Locale.US, "%.1f م.ب", bytes / (1024.0 * 1024.0))
