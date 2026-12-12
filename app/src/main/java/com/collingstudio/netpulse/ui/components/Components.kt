package com.collingstudio.netpulse.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.ui.theme.NpTheme

@Composable
fun NetPulseLogo(modifier: Modifier = Modifier, logoSize: Dp = 40.dp) {
    val red = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(logoSize)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(color = red, cornerRadius = CornerRadius(w * 0.28f, w * 0.28f))
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.54f); lineTo(w * 0.33f, h * 0.54f); lineTo(w * 0.43f, h * 0.30f)
            lineTo(w * 0.56f, h * 0.74f); lineTo(w * 0.65f, h * 0.44f); lineTo(w * 0.71f, h * 0.54f)
            lineTo(w * 0.84f, h * 0.54f)
        }
        drawPath(p, Color.White, style = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NpScaffold(
    title: String,
    onBack: (() -> Unit)?,
    topLevel: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (topLevel) WindowInsets(0, 0, 0, 0) else WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    } else navigationIcon?.invoke()
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        content = content,
    )
}

fun contentPad(p: PaddingValues) = PaddingValues(
    start = 16.dp, end = 16.dp,
    top = p.calculateTopPadding() + 8.dp,
    bottom = p.calculateBottomPadding() + 24.dp,
)

@Composable
fun NpCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = colors, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = colors, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
fun MetricTile(label: String, value: String, unit: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = accent, maxLines = 1)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.size(4.dp))
                Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
fun TileRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.weight(0.58f))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        if (icon != null) { Icon(icon, null); Spacer(Modifier.size(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
    }
}

/** Large circular START button with a soft pulsing halo. */
@Composable
fun StartButton(label: String, running: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val halo by transition.animateFloat(
        initialValue = 1f, targetValue = if (running) 1.22f else 1.12f,
        animationSpec = infiniteRepeatable(tween(if (running) 700 else 1600), RepeatMode.Reverse), label = "halo",
    )
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(164.dp).scale(halo).clip(CircleShape).background(primary.copy(alpha = 0.18f)))
        Box(
            Modifier.size(150.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(primary, primary.copy(alpha = 0.78f))))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center)
        }
    }
}

fun gaugeMax(v: Double): Double = listOf(10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1000.0, 2500.0, 10000.0).firstOrNull { v <= it * 0.92 } ?: 10000.0

@Composable
fun SpeedGauge(value: Double, centerText: String, caption: String, modifier: Modifier = Modifier) {
    val max = gaugeMax(value)
    val target = (value / max).coerceIn(0.0, 1.0).toFloat()
    val sweep by animateFloatAsState(target, tween(250), label = "gauge")
    val track = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    Box(modifier.size(230.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val dim = this.size.minDimension - stroke
            val topLeft = Offset(stroke / 2 + (this.size.width - this.size.minDimension) / 2, stroke / 2)
            drawArc(track, 150f, 240f, false, topLeft, Size(dim, dim), style = Stroke(stroke, cap = StrokeCap.Round))
            if (sweep > 0.001f) {
                drawArc(
                    Brush.sweepGradient(listOf(primary.copy(alpha = 0.6f), primary)), 150f, 240f * sweep, false,
                    topLeft, Size(dim, dim), style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerText, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp))
            Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Minimal line chart. Null values are drawn as red "lost sample" ticks and break the line. */
@Composable
fun LineChart(
    values: List<Double?>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    unit: String = "",
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val lossColor = MaterialTheme.colorScheme.error
    val nums = values.filterNotNull()
    val maxV = ((nums.maxOrNull() ?: 1.0).coerceAtLeast(1.0)) * 1.15
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("max %.0f %s".format(maxV / 1.15, unit), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val w = this.size.width
            val h = this.size.height
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            if (values.isEmpty()) return@Canvas
            fun x(i: Int) = if (values.size == 1) w / 2 else w * i / (values.size - 1)
            fun y(v: Double) = (h - (v / maxV).toFloat() * h).coerceIn(2f, h - 2f)

            var segment = mutableListOf<Offset>()
            fun flush() {
                if (segment.size >= 2) {
                    val line = Path().apply { moveTo(segment[0].x, segment[0].y); segment.drop(1).forEach { lineTo(it.x, it.y) } }
                    val fill = Path().apply {
                        addPath(line); lineTo(segment.last().x, h); lineTo(segment.first().x, h); close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)))
                    drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else if (segment.size == 1) {
                    drawCircle(color, 3.dp.toPx(), segment[0])
                }
                segment = mutableListOf()
            }
            values.forEachIndexed { i, v ->
                if (v == null) {
                    flush()
                    drawLine(lossColor, Offset(x(i), h - 14.dp.toPx()), Offset(x(i), h), strokeWidth = 2.dp.toPx())
                } else segment.add(Offset(x(i), y(v)))
            }
            flush()
            values.lastOrNull()?.let { drawCircle(color, 4.5.dp.toPx(), Offset(x(values.size - 1), y(it))) }
        }
    }
}

@Composable
fun PulseDot(color: Color, active: Boolean) {
    val t = rememberInfiniteTransition(label = "dot")
    val a by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dotAlpha")
    Box(Modifier.size(12.dp).alpha(if (active) a else 1f).clip(CircleShape).background(color))
}
