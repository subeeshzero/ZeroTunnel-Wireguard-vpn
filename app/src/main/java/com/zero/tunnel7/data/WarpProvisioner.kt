package com.zero.tunnel7.data

import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generates a Curve25519 WireGuard keypair and registers an anonymous
 * Cloudflare WARP tunnel automatically on first connect.
 */
object WarpProvisioner {

    private val regEndpoints = listOf(
        "https://api.cloudflareclient.com/v0a2405/reg",
        "https://api.cloudflareclient.com/v0a2158/reg"
    )

    private const val DEFAULT_WARP_PEER_PUB = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="

    suspend fun getOrRegister(prefs: PrefsManager): WarpCredentials = withContext(Dispatchers.IO) {
        prefs.getWarpCredentials()?.let { return@withContext it }

        val keyPair = KeyPair()
        val privateKey = keyPair.privateKey.toBase64()
        val publicKey = keyPair.publicKey.toBase64()

        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val tos = sdf.format(Date())

        val payload = JSONObject().apply {
            put("key", publicKey)
            put("install_id", "")
            put("fcm_token", "")
            put("tos", tos)
            put("model", "Android")
            put("serial_number", "")
            put("locale", "en_US")
        }.toString()

        var lastError: Exception? = null
        for (urlStr in regEndpoints) {
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 10000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("User-Agent", "okhttp/3.12.1")
                    setRequestProperty("CF-Client-Version", "a-6.10-2158")
                }

                OutputStreamWriter(conn.outputStream).use { it.write(payload) }

                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val config = json.getJSONObject("config")
                    val iface = config.getJSONObject("interface")
                    val addresses = iface.getJSONObject("addresses")
                    val v4 = addresses.optString("v4", "172.16.0.2")
                    val v6 = addresses.optString("v6", "")
                    val peers = config.getJSONArray("peers")
                    val peerPub = if (peers.length() > 0) {
                        peers.getJSONObject(0).optString("public_key", DEFAULT_WARP_PEER_PUB)
                    } else {
                        DEFAULT_WARP_PEER_PUB
                    }

                    val creds = WarpCredentials(
                        privateKey = privateKey,
                        peerPublicKey = peerPub,
                        addressV4 = v4,
                        addressV6 = v6
                    )
                    prefs.saveWarpCredentials(creds)
                    return@withContext creds
                } else {
                    lastError = Exception("WARP registration HTTP ${conn.responseCode}")
                }
            } catch (e: Exception) {
                lastError = e
            }
        }

        throw lastError ?: Exception("Unable to register WireGuard credentials")
    }

    fun buildWireGuardConfig(
        route: TunnelRoute,
        warpCreds: WarpCredentials?,
        settings: AppSettings,
        selfPackage: String
    ): String {
        val dnsLine = when {
            settings.adBlocker -> "94.140.14.14, 94.140.15.15"
            settings.dnsLeakProtection -> "1.1.1.1, 1.0.0.1"
            else -> "1.1.1.1, 8.8.8.8"
        }

        val excluded = buildSet {
            add(selfPackage)
            if (settings.splitTunneling) {
                addAll(settings.excludedPackages)
            }
        }
        val excludedLine = if (excluded.isNotEmpty()) {
            "ExcludedApplications = ${excluded.joinToString(", ")}"
        } else {
            ""
        }

        if (!route.isWarpNode && !route.customConfig.isNullOrBlank()) {
            val lines = route.customConfig.lines().toMutableList()
            val result = mutableListOf<String>()
            var inInterface = false
            var injectedExtras = false

            for (raw in lines) {
                val trimmed = raw.trim()
                if (trimmed.equals("[Interface]", ignoreCase = true)) {
                    inInterface = true
                    result.add(trimmed)
                    continue
                }
                if (trimmed.startsWith("[") && !trimmed.equals("[Interface]", ignoreCase = true)) {
                    if (inInterface && !injectedExtras) {
                        result.add("DNS = $dnsLine")
                        if (excludedLine.isNotEmpty()) result.add(excludedLine)
                        injectedExtras = true
                    }
                    inInterface = false
                    result.add(trimmed)
                    continue
                }
                if (inInterface) {
                    if (trimmed.startsWith("DNS", ignoreCase = true) ||
                        trimmed.startsWith("ExcludedApplications", ignoreCase = true)
                    ) {
                        continue
                    }
                }
                result.add(raw)
            }
            if (inInterface && !injectedExtras) {
                result.add("DNS = $dnsLine")
                if (excludedLine.isNotEmpty()) result.add(excludedLine)
            }
            return result.joinToString("\n")
        }

        val creds = warpCreds ?: error("Missing WireGuard credentials")
        val addrLine = if (creds.addressV6.isNotBlank()) {
            "${creds.addressV4}/32, ${creds.addressV6}/128"
        } else {
            "${creds.addressV4}/32"
        }

        return buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = ${creds.privateKey}")
            appendLine("Address = $addrLine")
            appendLine("DNS = $dnsLine")
            appendLine("MTU = 1280")
            if (excludedLine.isNotEmpty()) {
                appendLine(excludedLine)
            }
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = ${creds.peerPublicKey}")
            appendLine("AllowedIPs = 0.0.0.0/0, ::/0")
            appendLine("Endpoint = ${route.endpoint}")
            appendLine("PersistentKeepalive = 25")
        }
    }
}
