package com.zero.tunnel7.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.zero.tunnel7.data.AppSettings
import com.zero.tunnel7.data.ConnectionState
import com.zero.tunnel7.data.PrefsManager
import com.zero.tunnel7.data.RouteRepository
import com.zero.tunnel7.data.TunnelRoute
import com.zero.tunnel7.data.TunnelStats
import com.zero.tunnel7.data.WarpProvisioner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

object ZeroTunnelEngine {

    // Long-lived application scope so tunnel operations are NEVER cancelled by Service lifecycle
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val opMutex = Mutex()

    @Volatile
    private var backend: GoBackend? = null

    @Volatile
    private var isTransitioning: Boolean = false

    private val tunnel = object : Tunnel {
        override fun getName(): String = "ZeroTunnel"
        override fun onStateChange(newState: Tunnel.State) {
            if (newState == Tunnel.State.DOWN && !isTransitioning && _connectionState.value == ConnectionState.CONNECTED) {
                statsJob?.cancel()
                statsJob = null
                _connectionState.value = ConnectionState.DISCONNECTED
                _stats.value = TunnelStats()
            }
        }
    }

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _routes = MutableStateFlow(RouteRepository.defaultRoutes)
    val routes: StateFlow<List<TunnelRoute>> = _routes.asStateFlow()

    private val _activeRoute = MutableStateFlow(RouteRepository.defaultRoutes.first())
    val activeRoute: StateFlow<TunnelRoute> = _activeRoute.asStateFlow()

    private val _stats = MutableStateFlow(TunnelStats())
    val stats: StateFlow<TunnelStats> = _stats.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var statsJob: Job? = null
    private var connectedStartMs: Long = 0L
    private var prevRxBytes: Long = 0L
    private var prevTxBytes: Long = 0L
    private var initialized = false

    fun init(context: Context) {
        val appCtx = context.applicationContext
        if (backend == null) {
            backend = GoBackend(appCtx)
        }
        if (!initialized) {
            initialized = true
            val prefs = PrefsManager(appCtx)
            _settings.value = prefs.loadSettings()
            val loaded = RouteRepository.loadAllRoutesSync(prefs)
            _routes.value = loaded
            val savedId = prefs.getSelectedRouteId()
            _activeRoute.value = loaded.firstOrNull { it.id == savedId } ?: loaded.first()
            refreshPings()
        }
    }

    fun markConnecting(route: TunnelRoute? = null) {
        if (route != null) {
            _activeRoute.value = route
        }
        _lastError.value = null
        _connectionState.value = ConnectionState.CONNECTING
    }

    fun selectRoute(context: Context, route: TunnelRoute) {
        _activeRoute.value = route
        PrefsManager(context.applicationContext).setSelectedRouteId(route.id)
    }

    fun updateSettings(context: Context, newSettings: AppSettings) {
        _settings.value = newSettings
        PrefsManager(context.applicationContext).saveSettings(newSettings)
    }

    fun refreshRoutes(context: Context) {
        engineScope.launch {
            val prefs = PrefsManager(context.applicationContext)
            val loaded = RouteRepository.loadAllRoutes(prefs)
            _routes.value = loaded
            refreshPings()
        }
    }

    fun refreshPings() {
        engineScope.launch {
            val measured = RouteRepository.measurePings(_routes.value)
            _routes.value = measured
            val currentId = _activeRoute.value.id
            measured.firstOrNull { it.id == currentId }?.let { _activeRoute.value = it }
        }
    }

    fun addCustomRoute(context: Context, name: String, rawConf: String): Boolean {
        val parsed = RouteRepository.parseImportedConfig(name, rawConf) ?: return false
        val prefs = PrefsManager(context.applicationContext)
        val updatedCustom = listOf(parsed) + prefs.getCustomRoutes()
        prefs.saveCustomRoutes(updatedCustom)
        refreshRoutes(context)
        selectRoute(context, parsed)
        return true
    }

    fun deleteCustomRoute(context: Context, id: String) {
        val prefs = PrefsManager(context.applicationContext)
        val remaining = prefs.getCustomRoutes().filterNot { it.id == id }
        prefs.saveCustomRoutes(remaining)
        refreshRoutes(context)
    }

    fun pickFastestRoute(): TunnelRoute {
        val list = _routes.value
        val valid = list.filter { it.pingMs > 0 }
        return valid.minByOrNull { it.pingMs } ?: list.first()
    }

    fun connectAsync(context: Context, targetRoute: TunnelRoute? = null, onComplete: (Boolean) -> Unit = {}) {
        val appCtx = context.applicationContext
        markConnecting(targetRoute)
        engineScope.launch {
            val ok = connectInternal(appCtx, targetRoute)
            withContext(Dispatchers.Main.immediate) {
                onComplete(ok)
            }
        }
    }

    fun disconnectAsync(context: Context, onComplete: () -> Unit = {}) {
        val appCtx = context.applicationContext
        engineScope.launch {
            disconnectInternal(appCtx)
            withContext(Dispatchers.Main.immediate) {
                onComplete()
            }
        }
    }

    suspend fun connectInternal(context: Context, targetRoute: TunnelRoute? = null): Boolean =
        opMutex.withLock {
            withContext(Dispatchers.IO) {
                val appCtx = context.applicationContext
                init(appCtx)
                val prefs = PrefsManager(appCtx)
                val route = targetRoute ?: _activeRoute.value
                selectRoute(appCtx, route)

                isTransitioning = true
                _lastError.value = null
                _connectionState.value = ConnectionState.CONNECTING

                try {
                    statsJob?.cancel()
                    statsJob = null
                    runCatching { backend?.setState(tunnel, Tunnel.State.DOWN, null) }

                    val warpCreds = if (route.isWarpNode) {
                        WarpProvisioner.getOrRegister(prefs)
                    } else {
                        null
                    }

                    val confText = WarpProvisioner.buildWireGuardConfig(
                        route = route,
                        warpCreds = warpCreds,
                        settings = _settings.value,
                        selfPackage = appCtx.packageName
                    )

                    val wgConfig = Config.parse(BufferedReader(StringReader(confText)))
                    val newState = backend?.setState(tunnel, Tunnel.State.UP, wgConfig)

                    if (newState == Tunnel.State.UP) {
                        connectedStartMs = System.currentTimeMillis()
                        val initialStats = runCatching { backend?.getStatistics(tunnel) }.getOrNull()
                        prevRxBytes = initialStats?.totalRx() ?: 0L
                        prevTxBytes = initialStats?.totalTx() ?: 0L
                        _connectionState.value = ConnectionState.CONNECTED
                        _stats.value = TunnelStats(virtualIp = "Resolving...")
                        startStatsLoop()
                        fetchVirtualIp()
                        ZeroTunnelTileService.requestSync(appCtx)
                        true
                    } else {
                        _connectionState.value = ConnectionState.DISCONNECTED
                        _stats.value = TunnelStats()
                        _lastError.value = "Tunnel failed to start"
                        ZeroTunnelTileService.requestSync(appCtx)
                        false
                    }
                } catch (e: Exception) {
                    _connectionState.value = ConnectionState.DISCONNECTED
                    _stats.value = TunnelStats()
                    _lastError.value = e.message ?: "Connection failed"
                    ZeroTunnelTileService.requestSync(appCtx)
                    false
                } finally {
                    isTransitioning = false
                }
            }
        }

    suspend fun disconnectInternal(context: Context) = opMutex.withLock {
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            init(appCtx)
            isTransitioning = true
            try {
                _connectionState.value = ConnectionState.DISCONNECTING
                statsJob?.cancel()
                statsJob = null
                runCatching { backend?.setState(tunnel, Tunnel.State.DOWN, null) }
                _connectionState.value = ConnectionState.DISCONNECTED
                _stats.value = TunnelStats()
                _lastError.value = null
                ZeroTunnelTileService.requestSync(appCtx)
            } finally {
                isTransitioning = false
            }
        }
    }

    private fun startStatsLoop() {
        statsJob?.cancel()
        statsJob = engineScope.launch {
            while (isActive && _connectionState.value == ConnectionState.CONNECTED) {
                delay(1000L)
                val wgStats = runCatching { backend?.getStatistics(tunnel) }.getOrNull()
                val rx = wgStats?.totalRx() ?: prevRxBytes
                val tx = wgStats?.totalTx() ?: prevTxBytes

                val deltaRx = (rx - prevRxBytes).coerceAtLeast(0L)
                val deltaTx = (tx - prevTxBytes).coerceAtLeast(0L)
                prevRxBytes = rx
                prevTxBytes = tx

                val dlMbps = (deltaRx * 8f) / 1_000_000f
                val ulMbps = (deltaTx * 8f) / 1_000_000f
                val elapsedSec = ((System.currentTimeMillis() - connectedStartMs) / 1000L).coerceAtLeast(0L)

                val current = _stats.value
                _stats.value = current.copy(
                    downloadMbps = dlMbps,
                    uploadMbps = ulMbps,
                    totalRxBytes = rx,
                    totalTxBytes = tx,
                    connectedSeconds = elapsedSec,
                    downloadHistory = (current.downloadHistory.drop(1) + dlMbps),
                    uploadHistory = (current.uploadHistory.drop(1) + ulMbps)
                )
            }
        }
    }

    private fun fetchVirtualIp() {
        engineScope.launch {
            delay(1000L)
            val ip = runCatching {
                val conn = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                conn.inputStream.bufferedReader().use { it.readText().trim() }
            }.getOrElse {
                runCatching {
                    val conn = (URL("https://1.1.1.1/cdn-cgi/trace").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 6000
                    }
                    conn.inputStream.bufferedReader().useLines { lines ->
                        lines.firstOrNull { it.startsWith("ip=") }?.substringAfter("ip=")?.trim()
                    } ?: "Encrypted Tunnel"
                }.getOrDefault("Encrypted Tunnel")
            }

            if (_connectionState.value == ConnectionState.CONNECTED) {
                _stats.value = _stats.value.copy(virtualIp = ip)
            }
        }
    }
}
