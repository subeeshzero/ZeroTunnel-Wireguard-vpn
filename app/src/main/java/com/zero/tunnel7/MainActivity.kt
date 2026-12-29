package com.zero.tunnel7

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.zero.tunnel7.data.PrefsManager
import com.zero.tunnel7.data.TunnelRoute
import com.zero.tunnel7.ui.ZeroTunnelApp
import com.zero.tunnel7.ui.theme.ZeroTunnelTheme
import com.zero.tunnel7.vpn.ZeroTunnelEngine
import com.zero.tunnel7.vpn.ZeroTunnelService

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_AUTO_CONNECT = "extra_auto_connect"
    }

    private var pendingRouteId: String? = null
    private var isBatteryUnrestricted by mutableStateOf(false)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            ZeroTunnelService.connect(this, pendingRouteId)
        }
        pendingRouteId = null
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        promptBatteryOptimizationOnceIfNeeded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ZeroTunnelEngine.init(applicationContext)
        refreshBatteryState()
        requestStartupPermissions()

        setContent {
            ZeroTunnelTheme {
                ZeroTunnelApp(
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onRequestBatteryProtection = { requestIgnoreBatteryOptimization() },
                    onRequestConnect = { route -> startConnectFlow(route) },
                    onRequestDisconnect = { ZeroTunnelService.disconnect(this) }
                )
            }
        }

        handleAutoConnectIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAutoConnectIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshBatteryState()
    }

    private fun handleAutoConnectIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_AUTO_CONNECT, false) == true) {
            intent.removeExtra(EXTRA_AUTO_CONNECT)
            startConnectFlow(ZeroTunnelEngine.activeRoute.value)
        }
    }

    private fun refreshBatteryState() {
        val pm = getSystemService(PowerManager::class.java)
        isBatteryUnrestricted = pm?.isIgnoringBatteryOptimizations(packageName) == true
    }

    private fun requestStartupPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        promptBatteryOptimizationOnceIfNeeded()
    }

    private fun promptBatteryOptimizationOnceIfNeeded() {
        refreshBatteryState()
        val prefs = PrefsManager(this)
        if (!isBatteryUnrestricted && !prefs.hasAskedBatteryOptimization()) {
            prefs.setAskedBatteryOptimization(true)
            requestIgnoreBatteryOptimization()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimization() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
            runCatching {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }.onFailure {
                runCatching {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        } else {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    private fun startConnectFlow(route: TunnelRoute?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            pendingRouteId = route?.id
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            ZeroTunnelService.connect(this, route?.id)
        }
    }
}
