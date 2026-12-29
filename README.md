# Zero Tunnel v1.2 (`com.zero.tunnel7`)

Clean, fast WireGuard/WARP Android tunnel built with Kotlin, Jetpack Compose, and `com.wireguard.android:tunnel`.

## v1.2 Highlights
- Restored **Quick Settings Tile** (`Zero Tunnel`) so you can toggle VPN ON/OFF directly from the notification shade.
- Zero idle notifications when disconnected; active live-speed foreground notification only while connected.
- Race-free `Mutex` engine scope (no `Job was cancelled` or stuck `Connecting...` bugs).
- Honest WARP edge routes, fast `1.1.1.1` DNS by default (Ad Blocker off by default), automatic Notification + Battery protection prompts, and direct Instagram developer link (`@subeesh.zero`).
