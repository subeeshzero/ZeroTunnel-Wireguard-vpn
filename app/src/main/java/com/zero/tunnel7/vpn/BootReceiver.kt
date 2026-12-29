package com.zero.tunnel7.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.zero.tunnel7.data.PrefsManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = PrefsManager(context).loadSettings()
        if (settings.autoConnect && VpnService.prepare(context) == null) {
            ZeroTunnelService.connect(context)
        }
    }
}
