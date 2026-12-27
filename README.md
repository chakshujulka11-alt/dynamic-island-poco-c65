# Dynamic Island for Poco C65 (MIUI / HyperOS)

An Apple-inspired Dynamic Island Android app designed specifically for the **Poco C65** teardrop notch and MIUI 14 / HyperOS — built using 100% policy-compliant Android APIs.

## Features
- **Music Control**: Live album art, track title & artist, animated equalizer wave, interactive seek bar, and Play/Pause/Next/Previous controls across Spotify, YouTube Music, Apple Music, and local players.
- **Smart Notifications**: Incoming notification pill banner that expands with **Open** and **Dismiss** actions.
- **Quick Controls**: Torch (Flashlight), Sound/Vibrate toggle, Internet & Wi-Fi panel, Bluetooth settings, Volume panel, and Quick Camera.
- **Quick Apps**: Pin up to 6 favorite apps inside the island's app launcher drawer.
- **Poco C65 Teardrop Preset**: One-tap sizing & offset preset plus fine-grained width, height, X/Y offset, corner radius, border glow, auto-collapse, haptics, and hide-in-landscape settings.
- **MIUI Setup Guide**: Direct shortcuts to Autostart, Other Permissions (pop-up windows), and Battery Optimization settings.

## Google Play Policy & Privacy
- **No `AccessibilityService`** usage.
- **No `INTERNET` permission** — 100% offline & on-device.
- **No `QUERY_ALL_PACKAGES`** — uses standard `<queries>` `MAIN`/`LAUNCHER` intent.
- Prominent in-app **Permission Disclosure** before requesting Overlay or Notification Access.

## Build
```bash
gradle assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`
