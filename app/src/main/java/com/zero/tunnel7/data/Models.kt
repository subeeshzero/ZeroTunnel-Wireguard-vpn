package com.zero.tunnel7.data

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING
}

data class TunnelRoute(
    val id: String,
    val name: String,
    val subtitle: String,
    val badge: String,
    val endpoint: String,
    val protocol: String = "WireGuard",
    val pingMs: Int = -1,
    val isWarpNode: Boolean = true,
    val customConfig: String? = null
) {
    val displayTitle: String
        get() = if (subtitle.isNotBlank()) "$name • $subtitle" else name
}

data class TunnelStats(
    val downloadMbps: Float = 0f,
    val uploadMbps: Float = 0f,
    val totalRxBytes: Long = 0L,
    val totalTxBytes: Long = 0L,
    val connectedSeconds: Long = 0L,
    val virtualIp: String = "Not Connected",
    val downloadHistory: List<Float> = List(20) { 0f },
    val uploadHistory: List<Float> = List(20) { 0f }
) {
    val totalBytes: Long get() = totalRxBytes + totalTxBytes
}

data class AppSettings(
    val killSwitch: Boolean = false,
    val autoConnect: Boolean = false,
    val splitTunneling: Boolean = false,
    val adBlocker: Boolean = false,
    val dnsLeakProtection: Boolean = true,
    val protocolLabel: String = "WireGuard",
    val excludedPackages: Set<String> = emptySet()
)

data class WarpCredentials(
    val privateKey: String,
    val peerPublicKey: String,
    val addressV4: String,
    val addressV6: String
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)
