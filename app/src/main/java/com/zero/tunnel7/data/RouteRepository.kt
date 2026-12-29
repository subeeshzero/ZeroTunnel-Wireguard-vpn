package com.zero.tunnel7.data

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

object RouteRepository {

    val defaultRoutes: List<TunnelRoute> = listOf(
        TunnelRoute(
            id = "edge_auto",
            name = "Smart Edge",
            subtitle = "Auto Anycast • Port 2408",
            badge = "⚡",
            endpoint = "engage.cloudflareclient.com:2408"
        ),
        TunnelRoute(
            id = "edge_1",
            name = "Edge Route 1",
            subtitle = "WARP Node • Port 2408",
            badge = "🌐",
            endpoint = "162.159.192.1:2408"
        ),
        TunnelRoute(
            id = "edge_2",
            name = "Edge Route 2",
            subtitle = "Alt UDP • Port 1701",
            badge = "🌐",
            endpoint = "162.159.193.10:1701"
        ),
        TunnelRoute(
            id = "edge_3",
            name = "Edge Route 3",
            subtitle = "Alt UDP • Port 4500",
            badge = "🌐",
            endpoint = "162.159.195.5:4500"
        ),
        TunnelRoute(
            id = "edge_4",
            name = "Edge Route 4",
            subtitle = "Bypass Port • 854",
            badge = "🌐",
            endpoint = "188.114.97.7:854"
        ),
        TunnelRoute(
            id = "edge_5",
            name = "Edge Route 5",
            subtitle = "Standard Port • 500",
            badge = "🌐",
            endpoint = "188.114.98.12:500"
        ),
        TunnelRoute(
            id = "edge_6",
            name = "Edge Route 6",
            subtitle = "Backup Node • Port 2408",
            badge = "🌐",
            endpoint = "188.114.96.3:2408"
        ),
        TunnelRoute(
            id = "edge_7",
            name = "Edge Route 7",
            subtitle = "Low Latency • Port 2408",
            badge = "🌐",
            endpoint = "188.114.99.4:2408"
        )
    )

    fun loadAllRoutesSync(prefs: PrefsManager): List<TunnelRoute> {
        return prefs.getCustomRoutes() + defaultRoutes
    }

    suspend fun loadAllRoutes(prefs: PrefsManager): List<TunnelRoute> = withContext(Dispatchers.IO) {
        loadAllRoutesSync(prefs)
    }

    suspend fun measurePings(routes: List<TunnelRoute>): List<TunnelRoute> = coroutineScope {
        routes.map { route ->
            async(Dispatchers.IO) {
                val ms = measureEndpointLatency(route.endpoint)
                route.copy(pingMs = ms)
            }
        }.awaitAll()
    }

    private fun measureEndpointLatency(endpoint: String): Int {
        val host = extractHost(endpoint) ?: return -1
        val portsToTry = listOf(443, 80)
        for (port in portsToTry) {
            val start = SystemClock.elapsedRealtime()
            val ok = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 1500)
                }
                true
            }.getOrDefault(false)
            if (ok) {
                return (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
            }
        }
        return -1
    }

    private fun extractHost(endpoint: String): String? {
        val clean = endpoint.trim()
        if (clean.isEmpty()) return null
        return if (clean.startsWith("[")) {
            clean.substringAfter("[").substringBefore("]")
        } else {
            clean.substringBeforeLast(":")
        }
    }

    fun parseImportedConfig(name: String, rawConf: String): TunnelRoute? {
        val trimmed = rawConf.trim()
        if (!trimmed.contains("[Interface]", ignoreCase = true) ||
            !trimmed.contains("[Peer]", ignoreCase = true)
        ) {
            return null
        }
        val endpointLine = trimmed.lines()
            .firstOrNull { it.trim().startsWith("Endpoint", ignoreCase = true) }
            ?.substringAfter("=")
            ?.trim()
            ?: "Custom WireGuard"

        return TunnelRoute(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { "Custom Server" },
            subtitle = "Imported .conf",
            badge = "🛡️",
            endpoint = endpointLine,
            protocol = "WireGuard",
            pingMs = -1,
            isWarpNode = false,
            customConfig = trimmed
        )
    }
}
