package com.zero.tunnel7.vpn

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.zero.tunnel7.MainActivity
import com.zero.tunnel7.data.ConnectionState

/**
 * Clean 1-Tap Quick Settings Tile:
 * - Lives in the Quick Settings panel next to Wi-Fi / Mobile Data.
 * - Connects/Disconnects in background without opening the app (after 1st-time VPN consent).
 * - Leaves zero idle notifications when turned OFF.
 */
class ZeroTunnelTileService : TileService() {

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, ZeroTunnelTileService::class.java)
                )
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        ZeroTunnelEngine.init(applicationContext)
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        ZeroTunnelEngine.init(applicationContext)
        val state = ZeroTunnelEngine.connectionState.value

        if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
            qsTile?.apply {
                this.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    subtitle = "Disconnecting..."
                }
                updateTile()
            }
            ZeroTunnelService.disconnect(applicationContext)
        } else {
            val prepareIntent = VpnService.prepare(applicationContext)
            if (prepareIntent == null) {
                qsTile?.apply {
                    this.state = Tile.STATE_ACTIVE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        subtitle = "Connecting..."
                    }
                    updateTile()
                }
                ZeroTunnelService.connect(applicationContext)
            } else {
                // First-time Android VPN permission dialog requires launching MainActivity once
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(MainActivity.EXTRA_AUTO_CONNECT, true)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this, 99, launch,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(launch)
                }
            }
        }
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val state = ZeroTunnelEngine.connectionState.value
        val route = ZeroTunnelEngine.activeRoute.value

        tile.label = "Zero Tunnel"
        when (state) {
            ConnectionState.CONNECTED -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = route.name
                }
            }
            ConnectionState.CONNECTING -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Connecting..."
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Off"
                }
            }
        }
        tile.updateTile()
    }
}
