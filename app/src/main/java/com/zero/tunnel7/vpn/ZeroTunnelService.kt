package com.zero.tunnel7.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zero.tunnel7.MainActivity
import com.zero.tunnel7.R
import com.zero.tunnel7.data.ConnectionState
import com.zero.tunnel7.data.TunnelStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Race-free Active-Only Foreground Service:
 * - Never shows idle/disconnected notification.
 * - Never auto-kills during startup/connecting.
 * - Keeps active VPN notification visible while connected (prevents OS screen-off kills).
 * - Syncs Quick Settings Tile state in real time.
 */
class ZeroTunnelService : Service() {

    companion object {
        const val CHANNEL_ID = "zero_tunnel_live_v2"
        const val NOTIFICATION_ID = 718

        const val ACTION_CONNECT = "com.zero.tunnel7.ACTION_CONNECT"
        const val ACTION_DISCONNECT = "com.zero.tunnel7.ACTION_DISCONNECT"
        const val EXTRA_ROUTE_ID = "extra_route_id"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun connect(context: Context, routeId: String? = null) {
            val appCtx = context.applicationContext
            ZeroTunnelEngine.init(appCtx)
            val route = ZeroTunnelEngine.routes.value.firstOrNull { it.id == routeId }
            ZeroTunnelEngine.markConnecting(route)
            ZeroTunnelTileService.requestSync(appCtx)

            val intent = Intent(appCtx, ZeroTunnelService::class.java).apply {
                action = ACTION_CONNECT
                if (routeId != null) putExtra(EXTRA_ROUTE_ID, routeId)
            }
            ContextCompat.startForegroundService(appCtx, intent)
        }

        fun disconnect(context: Context) {
            val appCtx = context.applicationContext
            if (isServiceRunning) {
                val intent = Intent(appCtx, ZeroTunnelService::class.java).apply {
                    action = ACTION_DISCONNECT
                }
                runCatching {
                    appCtx.startService(intent)
                }.onFailure {
                    ZeroTunnelEngine.disconnectAsync(appCtx)
                }
            } else {
                ZeroTunnelEngine.disconnectAsync(appCtx)
                runCatching {
                    appCtx.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
                }
                ZeroTunnelTileService.requestSync(appCtx)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var wasEverConnected = false
    private var isConnectingNow = false

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        ZeroTunnelEngine.init(this)
        createNotificationChannel()
        startForegroundSafe(
            buildActiveNotification(
                ConnectionState.CONNECTING,
                ZeroTunnelEngine.stats.value
            )
        )
        observeEngine()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                isConnectingNow = true
                wasEverConnected = false

                val targetId = intent.getStringExtra(EXTRA_ROUTE_ID)
                val target = ZeroTunnelEngine.routes.value.firstOrNull { it.id == targetId }

                startForegroundSafe(
                    buildActiveNotification(
                        ConnectionState.CONNECTING,
                        TunnelStats()
                    )
                )

                if (VpnService.prepare(this) != null) {
                    isConnectingNow = false
                    val uiIntent = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(MainActivity.EXTRA_AUTO_CONNECT, true)
                    }
                    startActivity(uiIntent)
                    shutdownCompletely()
                    return START_NOT_STICKY
                }

                ZeroTunnelEngine.connectAsync(applicationContext, target) { success ->
                    isConnectingNow = false
                    ZeroTunnelTileService.requestSync(applicationContext)
                    if (success) {
                        wasEverConnected = true
                        updateNotification(
                            ZeroTunnelEngine.connectionState.value,
                            ZeroTunnelEngine.stats.value
                        )
                    } else {
                        shutdownCompletely()
                    }
                }
            }

            ACTION_DISCONNECT -> {
                isConnectingNow = false
                wasEverConnected = false
                ZeroTunnelEngine.disconnectAsync(applicationContext) {
                    shutdownCompletely()
                }
            }

            else -> {
                val st = ZeroTunnelEngine.connectionState.value
                if (st == ConnectionState.CONNECTED) {
                    wasEverConnected = true
                    startForegroundSafe(buildActiveNotification(st, ZeroTunnelEngine.stats.value))
                } else if (!isConnectingNow && st == ConnectionState.DISCONNECTED) {
                    shutdownCompletely()
                    return START_NOT_STICKY
                }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val st = ZeroTunnelEngine.connectionState.value
        if (!isConnectingNow && st == ConnectionState.DISCONNECTED) {
            shutdownCompletely()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun observeEngine() {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            combine(
                ZeroTunnelEngine.connectionState,
                ZeroTunnelEngine.stats,
                ZeroTunnelEngine.activeRoute
            ) { state, stats, _ ->
                Pair(state, stats)
            }.collect { (state, stats) ->
                when (state) {
                    ConnectionState.CONNECTED -> {
                        wasEverConnected = true
                        updateNotification(state, stats)
                    }
                    ConnectionState.CONNECTING -> {
                        updateNotification(state, stats)
                    }
                    ConnectionState.DISCONNECTED -> {
                        if (wasEverConnected && !isConnectingNow) {
                            shutdownCompletely()
                        }
                    }
                    ConnectionState.DISCONNECTING -> Unit
                }
            }
        }
    }

    private fun shutdownCompletely() {
        isConnectingNow = false
        wasEverConnected = false
        observerJob?.cancel()
        runCatching {
            getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }
        ZeroTunnelTileService.requestSync(applicationContext)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zero Tunnel Live Status",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Displays real-time VPN speed and protects active tunnel in background"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafe(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(state: ConnectionState, stats: TunnelStats) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildActiveNotification(state, stats))
    }

    private fun buildActiveNotification(state: ConnectionState, stats: TunnelStats): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this, 10, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, ZeroTunnelService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPi = PendingIntent.getService(
            this, 12, disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val route = ZeroTunnelEngine.activeRoute.value
        val pingText = if (route.pingMs > 0) " • ${route.pingMs}ms" else ""

        val title = when (state) {
            ConnectionState.CONNECTED -> "Zero Tunnel • ${route.name}$pingText"
            else -> "Zero Tunnel • Connecting..."
        }

        val body = when (state) {
            ConnectionState.CONNECTED -> {
                val dl = formatSpeed(stats.downloadMbps)
                val ul = formatSpeed(stats.uploadMbps)
                val total = formatBytes(stats.totalBytes)
                "↓ $dl   ↑ $ul  •  $total"
            }
            else -> "Starting encrypted WireGuard tunnel..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_zero_tunnel)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", disconnectPi)
            .build()
    }

    private fun formatSpeed(mbps: Float): String {
        return if (mbps < 1f) {
            String.format(Locale.US, "%.0f Kbps", mbps * 1000f)
        } else {
            String.format(Locale.US, "%.1f Mbps", mbps)
        }
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        observerJob?.cancel()
        serviceScope.cancel()
        ZeroTunnelTileService.requestSync(applicationContext)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
