package com.zero.tunnel7.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.zero.tunnel7.data.ConnectionState
import com.zero.tunnel7.data.TunnelRoute
import com.zero.tunnel7.ui.screens.HomeScreen
import com.zero.tunnel7.ui.screens.RoutesScreen
import com.zero.tunnel7.ui.screens.SettingsScreen
import com.zero.tunnel7.ui.screens.StatsScreen
import com.zero.tunnel7.ui.theme.BgDeep
import com.zero.tunnel7.ui.theme.BgMid
import com.zero.tunnel7.ui.theme.CardBg
import com.zero.tunnel7.ui.theme.CyanNeon
import com.zero.tunnel7.ui.theme.TextSecondary
import com.zero.tunnel7.vpn.ZeroTunnelEngine

@Composable
fun ZeroTunnelApp(
    isBatteryUnrestricted: Boolean,
    onRequestBatteryProtection: () -> Unit,
    onRequestConnect: (TunnelRoute?) -> Unit,
    onRequestDisconnect: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val state by ZeroTunnelEngine.connectionState.collectAsState()
    val routes by ZeroTunnelEngine.routes.collectAsState()
    val activeRoute by ZeroTunnelEngine.activeRoute.collectAsState()
    val stats by ZeroTunnelEngine.stats.collectAsState()
    val settings by ZeroTunnelEngine.settings.collectAsState()
    val errorMsg by ZeroTunnelEngine.lastError.collectAsState()

    val tabs = listOf(
        Pair("Home", Icons.Rounded.Home),
        Pair("Routes", Icons.Rounded.Dns),
        Pair("Stats", Icons.Rounded.BarChart),
        Pair("Settings", Icons.Rounded.Settings)
    )

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            NavigationBar(containerColor = CardBg) {
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CyanNeon,
                            selectedTextColor = CyanNeon,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = CyanNeon.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BgDeep, BgMid, BgDeep)))
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    state = state,
                    route = activeRoute,
                    stats = stats,
                    errorMessage = errorMsg,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onRequestBatteryProtection = onRequestBatteryProtection,
                    onToggleConnect = {
                        if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
                            onRequestDisconnect()
                        } else {
                            onRequestConnect(activeRoute)
                        }
                    },
                    onOpenRoutes = { selectedTab = 1 }
                )
                1 -> RoutesScreen(
                    routes = routes,
                    activeRoute = activeRoute,
                    onSelectAndConnect = { rt ->
                        ZeroTunnelEngine.selectRoute(context, rt)
                        onRequestConnect(rt)
                        selectedTab = 0
                    },
                    onSmartConnect = {
                        val fastest = ZeroTunnelEngine.pickFastestRoute()
                        ZeroTunnelEngine.selectRoute(context, fastest)
                        onRequestConnect(fastest)
                        selectedTab = 0
                    },
                    onRefreshPings = { ZeroTunnelEngine.refreshPings() },
                    onImportConfig = { name, conf ->
                        ZeroTunnelEngine.addCustomRoute(context, name, conf)
                    },
                    onDeleteCustom = { id ->
                        ZeroTunnelEngine.deleteCustomRoute(context, id)
                    }
                )
                2 -> StatsScreen(
                    state = state,
                    stats = stats,
                    settings = settings
                )
                3 -> SettingsScreen(
                    settings = settings,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onRequestBatteryProtection = onRequestBatteryProtection,
                    onUpdateSettings = { updated ->
                        ZeroTunnelEngine.updateSettings(context, updated)
                    }
                )
            }
        }
    }
}
