package com.zero.tunnel7.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zero.tunnel7.data.ConnectionState
import com.zero.tunnel7.data.TunnelRoute
import com.zero.tunnel7.data.TunnelStats
import com.zero.tunnel7.ui.theme.AmberWarn
import com.zero.tunnel7.ui.theme.CardBg
import com.zero.tunnel7.ui.theme.CardBorder
import com.zero.tunnel7.ui.theme.CyanNeon
import com.zero.tunnel7.ui.theme.GreenGood
import com.zero.tunnel7.ui.theme.TextPrimary
import com.zero.tunnel7.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun HomeScreen(
    state: ConnectionState,
    route: TunnelRoute,
    stats: TunnelStats,
    errorMessage: String?,
    isBatteryUnrestricted: Boolean,
    onRequestBatteryProtection: () -> Unit,
    onToggleConnect: () -> Unit,
    onOpenRoutes: () -> Unit
) {
    val isConnected = state == ConnectionState.CONNECTED
    val isConnecting = state == ConnectionState.CONNECTING

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Zero Tunnel",
                    tint = CyanNeon,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Zero Tunnel",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!isBatteryUnrestricted) {
                Surface(
                    modifier = Modifier.clickable { onRequestBatteryProtection() },
                    shape = RoundedCornerShape(20.dp),
                    color = AmberWarn.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "Allow Background",
                            tint = AmberWarn,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Anti-Kill",
                            color = AmberWarn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.6f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            contentAlignment = Alignment.Center
        ) {
            WorldDotMapBackdrop(modifier = Modifier.fillMaxSize())

            val glowColor = when {
                isConnected -> CyanNeon
                isConnecting -> Color(0xFF42C8FF)
                else -> Color(0xFF28586E)
            }

            Box(
                modifier = Modifier
                    .size((196 * if (isConnected || isConnecting) pulseScale else 1f).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = if (isConnected) 0.32f else 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A2431))
                    .border(
                        width = 3.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(glowColor, glowColor.copy(alpha = 0.4f))
                        ),
                        shape = CircleShape
                    )
                    .clickable { onToggleConnect() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = if (isConnected) 0.35f else 0.12f),
                                    Color(0xFF091B26)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Toggle Tunnel",
                        tint = if (isConnected || isConnecting) CyanNeon else TextSecondary,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        }

        Text(
            text = when (state) {
                ConnectionState.CONNECTED -> "CONNECTED"
                ConnectionState.CONNECTING -> "CONNECTING..."
                ConnectionState.DISCONNECTING -> "DISCONNECTING..."
                ConnectionState.DISCONNECTED -> "DISCONNECTED"
            },
            color = if (isConnected) CyanNeon else TextSecondary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = formatDuration(stats.connectedSeconds),
            color = TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = Color(0xFFFF6B6B),
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.weight(0.6f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenRoutes() },
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = route.badge, fontSize = 24.sp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = route.displayTitle,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val sub = if (route.pingMs > 0) "Active Edge • ${route.pingMs} ms" else "WireGuard • ${route.endpoint}"
                    Text(
                        text = "• $sub",
                        color = GreenGood,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Change Route",
                    tint = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SpeedMiniCard(
                modifier = Modifier.weight(1f),
                label = "Download",
                mbps = stats.downloadMbps,
                history = stats.downloadHistory,
                accentColor = GreenGood,
                isDownload = true
            )
            SpeedMiniCard(
                modifier = Modifier.weight(1f),
                label = "Upload",
                mbps = stats.uploadMbps,
                history = stats.uploadHistory,
                accentColor = CyanNeon,
                isDownload = false
            )
        }
    }
}

@Composable
private fun SpeedMiniCard(
    modifier: Modifier,
    label: String,
    mbps: Float,
    history: List<Float>,
    accentColor: Color,
    isDownload: Boolean
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isDownload) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = label, color = TextSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f Mbps", mbps),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                MiniSparkline(
                    values = history.takeLast(10),
                    color = accentColor,
                    modifier = Modifier.size(width = 44.dp, height = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniSparkline(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v / maxVal) * size.height * 0.85f) - 2f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun WorldDotMapBackdrop(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val cols = 28
        val rows = 12
        val dx = size.width / cols
        val dy = size.height / rows
        for (r in 1 until rows) {
            for (c in 1 until cols) {
                val nx = c.toFloat() / cols
                val ny = r.toFloat() / rows
                val inBand = (ny in 0.22f..0.78f) && ((c * 7 + r * 13) % 5 != 0)
                if (inBand) {
                    val alpha = if (nx in 0.25f..0.75f && ny in 0.28f..0.72f) 0.22f else 0.10f
                    drawCircle(
                        color = CyanNeon.copy(alpha = alpha),
                        radius = 2.dp.toPx(),
                        center = Offset(c * dx, r * dy)
                    )
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
