# ZeroTunnel

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-00E5A0?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Language-Kotlin%202.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![MinSDK](https://img.shields.io/badge/Min%20SDK-26-blue?style=flat-square)
![TargetSDK](https://img.shields.io/badge/Target%20SDK-35-00E5A0?style=flat-square)
![Architecture](https://img.shields.io/badge/Engine-Dual--Engine%20VPN-38BDF8?style=flat-square)

**ZeroTunnel** is a lightweight, ad-free, dual-engine Android VPN & proxy client built purely in Kotlin. It combines a built-in **OpenVPN TCP (Layer-3 TUN)** client for Japan VPNGate volunteer servers with a **Local SOCKS5/HTTP Proxy Bridge**, complete with real-time traffic graphing, live IP verification, split tunneling, custom DNS, and Android 14–16 / OriginOS background service reliability.

---

## Key Features

### Dual-Engine Architecture
Switch seamlessly between two independent engines directly from the **Home** screen or **Settings**:

| Engine Mode | Protocol / Layer | Best For |
| :--- | :--- | :--- |
| **Japan VPNGate** | Pure-Kotlin OpenVPN TCP + TLS + AES-CBC/GCM (`0.0.0.0/0` TUN) | Full-device encrypted VPN routing with low Captcha rates |
| **Normal Proxy Mode** | Built-in Local SOCKS5 / HTTP Bridge (`VpnService` HTTP Proxy) | Lightweight browsing, fast server switching, and custom proxy nodes |

### Core Capabilities
* **On-Device Server Discovery:** Fetches live server lists directly on the device—no backend server, no static `servers.json`, and no background scraping scripts required.
* **ISP-Block Bypass for VPNGate:** Automatically falls back across HTTPS relay mirrors and temporary proxy-assisted bootstrapping if `vpngate.net` is restricted by an ISP.
* **Auto-Verify Toggle:** Choose between automatic end-to-end tunnel verification (listing only reachable servers sorted by latency) or loading the full raw server list immediately.
* **Custom Node & Config Import:** Paste `socks5://`, `http://`, `ip:port`, or raw `.ovpn` configuration text directly in-app.
* **Real-Time Traffic Graph & Telemetry:** Live download/upload speed waveform (`LiveSpeedGraphView`), total session data counters, connection timer, and live external IP + country verification through the active tunnel.
* **Custom DNS Selection:** Switch between Cloudflare (`1.1.1.1`), Google (`8.8.8.8`), AdGuard (`94.140.14.14`), and Quad9 (`9.9.9.9`).
* **Split Tunneling:** Select installed apps to bypass the VPN tunnel.
* **Auto-Failover:** Automatically attempts backup servers if the selected node goes offline.
* **Background & OEM Protection (Android 14–16 / Vivo / iQOO):**
  * Compliant `FOREGROUND_SERVICE_SPECIAL_USE` notification displaying live ↓/↑ speeds, duration, and a one-tap **Disconnect** action.
  * Built-in permission status checks for **Android VPN**, **Notifications**, and **Unrestricted Battery**, plus a direct shortcut to Vivo/iQOO background power settings.
  * Configurable **Keep VPN Alive When App Swiped** toggle.
* **Diagnostics & Crash Recovery:** Live diagnostic log popup with one-tap copy and a dedicated global crash handler (`CrashActivity`) for instant error reporting.

---

## Tech Stack

* **Language:** Kotlin 2.0.21 with Coroutines & `StateFlow`
* **Build System:** Gradle 8.9 / Android Gradle Plugin 8.7.3 (JDK 17)
* **UI:** Material 3 AMOLED Dark Theme, Edge-to-Edge `WindowInsets`, Custom Canvas Graph (`LiveSpeedGraphView`), `RecyclerView`
* **Networking & Crypto:**
  * Android `VpnService` (`tun` interface & `ProxyInfo`)
  * Pure-Kotlin OpenVPN TCP client (`SSLEngine`, PKCS#1/PKCS#8 PEM key parser, TLS 1.0 PRF key expansion, `AES/CBC/PKCS5Padding` + `HmacSHA1`/`HmacSHA256`, `AES/GCM/NoPadding`)
  * Pure-Kotlin multithreaded HTTP/CONNECT & SOCKS5 local relay (`LocalProxyBridge`)

---

## Project Structure

```text
├── .github/workflows/
│   └── build-apk.yml                # Manual-trigger GitHub Actions APK builder
├── app/
│   ├── build.gradle.kts             # App dependencies & SDK configuration
│   └── src/main/
│       ├── AndroidManifest.xml      # Permissions, FGS specialUse, activities & service
│       ├── java/com/zero/proxy7/
│       │   ├── MainActivity.kt      # 3-tab UI (Home, Servers, Settings) & permission flows
│       │   ├── ZeroProxyApp.kt      # Application entry & global crash catcher
│       │   ├── CrashActivity.kt     # Isolated crash viewer with copyable stacktrace
│       │   ├── data/
│       │   │   └── ServerRepository.kt   # VPNGate + proxy feeds, ISP bypass & GeoIP
│       │   ├── model/
│       │   │   └── ProxyNode.kt          # Node metadata, flags & protocol types
│       │   ├── ui/
│       │   │   ├── LiveSpeedGraphView.kt # Real-time dual-line speed chart
│       │   │   └── ServerAdapter.kt      # Verified country/server list adapter
│       │   ├── util/
│       │   │   ├── AppLogger.kt          # Thread-safe in-memory log buffer
│       │   │   └── SettingsManager.kt    # SharedPreferences wrapper
│       │   └── vpn/
│       │       ├── OpenVpnTcpClient.kt   # Built-in OpenVPN TCP/TLS/AEAD engine
│       │       ├── LocalProxyBridge.kt   # Built-in SOCKS5/HTTP local proxy bridge
│       │       ├── ZeroVpnService.kt     # Foreground VpnService & live ticker
│       │       └── VpnStateHolder.kt     # Reactive StateFlow UI state
│       └── res/                     # Material 3 dark layouts, colors & vector drawables
├── build.gradle.kts
└── settings.gradle.kts
```

---

## Building the APK

### Option 1: Android Studio (Local Build)
1. Clone or extract the repository:
   ```bash
   git clone [https://github.com/](https://github.com/)<your-username>/ZeroTunnel.git
   ```
2. Open the project folder in **Android Studio** (JDK 17 required).
3. Wait for Gradle Sync to finish.
4. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)** (or run directly on a connected device).
5. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

### Option 2: GitHub Actions (Manual Cloud Build)
1. Push the repository to GitHub with `.github/workflows/build-apk.yml`.
2. Open the **Actions** tab → select **Build Zero Proxy v4 APK**.
3. Click **Run workflow** (triggered manually via `workflow_dispatch`).
4. Download the compiled APK from the **Artifacts** section once the build completes.

---

## Permissions Used

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Fetch server directories and establish VPN/proxy tunnels |
| `BIND_VPN_SERVICE` | Create the Android system VPN interface |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the VPN tunnel active reliably on Android 14–16 |
| `POST_NOTIFICATIONS` | Display live connection status, speed, and Disconnect action |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent aggressive OEM battery killers from terminating the VPN |

---

## Disclaimer

ZeroTunnel is built for educational, networking, and privacy-testing purposes. Public volunteer servers (such as VPNGate relays and public proxies) are operated by third parties; availability, speed, and uptime depend on external hosts. Always follow local laws and network policies when using VPN or proxy services.
