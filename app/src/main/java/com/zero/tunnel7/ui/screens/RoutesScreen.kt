package com.zero.tunnel7.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zero.tunnel7.data.TunnelRoute
import com.zero.tunnel7.ui.theme.AmberWarn
import com.zero.tunnel7.ui.theme.CardBg
import com.zero.tunnel7.ui.theme.CardBgElevated
import com.zero.tunnel7.ui.theme.CardBorder
import com.zero.tunnel7.ui.theme.CyanNeon
import com.zero.tunnel7.ui.theme.GreenGood
import com.zero.tunnel7.ui.theme.TextPrimary
import com.zero.tunnel7.ui.theme.TextSecondary

@Composable
fun RoutesScreen(
    routes: List<TunnelRoute>,
    activeRoute: TunnelRoute,
    onSelectAndConnect: (TunnelRoute) -> Unit,
    onSmartConnect: () -> Unit,
    onRefreshPings: () -> Unit,
    onImportConfig: (name: String, conf: String) -> Boolean,
    onDeleteCustom: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }

    val filtered = remember(routes, query) {
        if (query.isBlank()) routes
        else routes.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true) ||
                it.endpoint.contains(query, ignoreCase = true)
        }
    }

    val bestPing = remember(routes) {
        routes.mapNotNull { if (it.pingMs > 0) it.pingMs else null }.minOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tunnel Routes",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Row {
                IconButton(onClick = onRefreshPings) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Ping", tint = CyanNeon)
                }
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Import WireGuard Config", tint = CyanNeon)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search routes or ports...", color = TextSecondary, fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardBg,
                unfocusedContainerColor = CardBg,
                focusedBorderColor = CyanNeon,
                unfocusedBorderColor = CardBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSmartConnect() },
            shape = RoundedCornerShape(16.dp),
            color = CardBgElevated,
            border = BorderStroke(1.2.dp, CyanNeon.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Fastest",
                    tint = CyanNeon,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fastest Edge",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Auto-pick lowest ping route",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                PingBadge(pingMs = bestPing ?: -1)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { route ->
                val selected = route.id == activeRoute.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAndConnect(route) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) CardBgElevated else CardBg,
                    border = BorderStroke(
                        width = if (selected) 1.2.dp else 1.dp,
                        color = if (selected) CyanNeon else CardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = route.badge, fontSize = 22.sp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = route.name,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = route.subtitle,
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        if (!route.isWarpNode) {
                            IconButton(
                                onClick = { onDeleteCustom(route.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        PingBadge(pingMs = route.pingMs)
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        ImportConfigDialog(
            onDismiss = { showImportDialog = false },
            onSave = { name, conf ->
                val ok = onImportConfig(name, conf)
                if (ok) showImportDialog = false
                ok
            }
        )
    }
}

@Composable
private fun PingBadge(pingMs: Int) {
    val color = when {
        pingMs <= 0 -> TextSecondary
        pingMs < 90 -> GreenGood
        pingMs < 200 -> AmberWarn
        else -> Color(0xFFFF6B6B)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (pingMs > 0) "$pingMs ms" else "-- ms",
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ImportConfigDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Boolean
) {
    var name by remember { mutableStateOf("") }
    var configText by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Import WireGuard (.conf)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Route Name (e.g. Proton NL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = configText,
                    onValueChange = {
                        configText = it
                        invalid = false
                    },
                    label = { Text("Paste [Interface] & [Peer] config") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                if (invalid) {
                    Text(
                        text = "Invalid WireGuard config. Must contain [Interface] and [Peer].",
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!onSave(name, configText)) invalid = true
            }) {
                Text("Add Route", color = CyanNeon)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
