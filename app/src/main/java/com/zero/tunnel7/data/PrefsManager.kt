package com.zero.tunnel7.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("zero_tunnel_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        return AppSettings(
            killSwitch = prefs.getBoolean("kill_switch", false),
            autoConnect = prefs.getBoolean("auto_connect", false),
            splitTunneling = prefs.getBoolean("split_tunneling", false),
            adBlocker = prefs.getBoolean("ad_blocker", false),
            dnsLeakProtection = prefs.getBoolean("dns_leak", true),
            protocolLabel = prefs.getString("protocol", "WireGuard") ?: "WireGuard",
            excludedPackages = prefs.getStringSet("excluded_pkgs", emptySet())?.toSet() ?: emptySet()
        )
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putBoolean("kill_switch", s.killSwitch)
            .putBoolean("auto_connect", s.autoConnect)
            .putBoolean("split_tunneling", s.splitTunneling)
            .putBoolean("ad_blocker", s.adBlocker)
            .putBoolean("dns_leak", s.dnsLeakProtection)
            .putString("protocol", s.protocolLabel)
            .putStringSet("excluded_pkgs", s.excludedPackages)
            .apply()
    }

    fun getSelectedRouteId(): String? = prefs.getString("selected_route_id", null)

    fun setSelectedRouteId(id: String) {
        prefs.edit().putString("selected_route_id", id).apply()
    }

    fun hasAskedBatteryOptimization(): Boolean =
        prefs.getBoolean("asked_battery_opt", false)

    fun setAskedBatteryOptimization(asked: Boolean) {
        prefs.edit().putBoolean("asked_battery_opt", asked).apply()
    }

    fun getWarpCredentials(): WarpCredentials? {
        val priv = prefs.getString("warp_priv", null) ?: return null
        val peer = prefs.getString("warp_peer", null) ?: return null
        val v4 = prefs.getString("warp_v4", null) ?: return null
        val v6 = prefs.getString("warp_v6", "") ?: ""
        return WarpCredentials(priv, peer, v4, v6)
    }

    fun saveWarpCredentials(creds: WarpCredentials) {
        prefs.edit()
            .putString("warp_priv", creds.privateKey)
            .putString("warp_peer", creds.peerPublicKey)
            .putString("warp_v4", creds.addressV4)
            .putString("warp_v6", creds.addressV6)
            .apply()
    }

    fun clearWarpCredentials() {
        prefs.edit()
            .remove("warp_priv")
            .remove("warp_peer")
            .remove("warp_v4")
            .remove("warp_v6")
            .apply()
    }

    fun getCustomRoutes(): List<TunnelRoute> {
        val raw = prefs.getString("custom_routes", "[]") ?: "[]"
        val list = mutableListOf<TunnelRoute>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    TunnelRoute(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        subtitle = obj.optString("subtitle", "Imported .conf"),
                        badge = obj.optString("badge", "🛡️"),
                        endpoint = obj.optString("endpoint", "Custom Endpoint"),
                        protocol = obj.optString("protocol", "WireGuard"),
                        pingMs = obj.optInt("pingMs", -1),
                        isWarpNode = false,
                        customConfig = obj.getString("customConfig")
                    )
                )
            }
        }
        return list
    }

    fun saveCustomRoutes(routes: List<TunnelRoute>) {
        val arr = JSONArray()
        routes.forEach { r ->
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("name", r.name)
            obj.put("subtitle", r.subtitle)
            obj.put("badge", r.badge)
            obj.put("endpoint", r.endpoint)
            obj.put("protocol", r.protocol)
            obj.put("pingMs", r.pingMs)
            obj.put("customConfig", r.customConfig ?: "")
            arr.put(obj)
        }
        prefs.edit().putString("custom_routes", arr.toString()).apply()
    }
}
