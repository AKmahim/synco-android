# Synco for Android

The phone remote: trackpad, keyboard and controls for a Mac or Windows PC running Synco.

← [Synco overview and all downloads](https://github.com/AKmahim/synco) · [Android](https://github.com/AKmahim/synco-android) · [Mac](https://github.com/AKmahim/synco-mac) · [Windows](https://github.com/AKmahim/synco-windows)

- [Install](#install)
- [Connect](#connect)
- [Using the remote](#using-the-remote)
- [Settings](#settings)
- [Troubleshooting](#troubleshooting)
- [Build from source](#build-from-source)
- [Project structure](#project-structure)

## Install

**Requires** Android 8.0 or newer.

1. Download `Synco-<version>-android.apk` from the [latest release](https://github.com/AKmahim/synco-android/releases/latest) on your phone. All platforms: [Synco releases](https://github.com/AKmahim/synco/releases/latest).
2. Open the downloaded file. If Android asks, allow your browser (or Files app) to **install unknown apps**, then tap **Install**.
3. If Google Play Protect warns about an unknown developer, tap **More details → Install anyway**.

Updates install over the previous version and keep your settings.

## Connect

1. Install and open Synco on your computer ([Mac](https://github.com/AKmahim/synco-mac) or [Windows](https://github.com/AKmahim/synco-windows)).
2. Open Synco on the phone. The **Connect to computer** screen lists computers found:
   - **Wi-Fi:** found automatically on the same network.
   - **Bluetooth:** tap **Allow** the first time to grant Bluetooth access.
3. Tap your computer and enter the 6-digit code shown in Synco Preferences on the computer.

Not listed? Tap **+**, then either **Scan QR Code** (on the computer: Preferences → Show QR Code) or type the computer's IP address.

## Using the remote

### Trackpad

| Gesture | Action |
|---|---|
| One finger | Move the pointer |
| Tap | Left click |
| Tap, then tap-and-hold and move | Drag |
| Two fingers | Scroll |
| Two-finger tap | Right click |
| Three-finger tap | Middle click |
| Three fingers up / down | Mission Control / App Exposé (Mac) · Task View (Windows) |
| Three fingers left / right | Switch Spaces (Mac) · virtual desktops (Windows) |

The **scroll strip** on the right scrolls with one finger; its arrows repeat while held. The **mouse buttons** under the trackpad press on touch and release on lift, so you can hold one and move with the other hand.

### Toolbar panels

| Panel | What it does |
|---|---|
| ▶ Media | Volume ± (hold to repeat), previous / next, play / pause, mute, full screen, close window |
| ⊞ Apps | Your Dock / taskbar apps (with running dots). Tap to open or switch to one |
| 🌐 Web | Back, forward, new tab, full screen, close tab, zoom, reload, home, new window, editable bookmarks |
| ⌨ Keyboard | The phone keyboard types on the computer, plus Esc, Tab, arrows, Backspace, Return |
| Fn | Esc, Tab, Insert / Home / PgUp / Delete / End / PgDn, arrows, and F1–F12 that switch to a numeric keypad (FN/NUM) |
| Ctrl | Sticky modifiers (Shift, Ctrl, Cmd/Win, Option/Alt). Tap once for the next key, twice to lock. Also App Switcher, Launchpad / Start and Show Desktop |
| ⏻ Power | Sleep, display off, lock, log out, restart, shut down (the last three ask first) |
| 📋 Clipboard | Copy text from the phone to the computer, or from the computer to the phone |

The bar at the top shows the computer and its active app. Tap it to switch computers. The **☰** menu has Computers, Settings and Disconnect.

## Settings

| Section | Options |
|---|---|
| Interface | Customize panels, mouse buttons, gyro mouse button (tilt to move), one-hand scroll strip, left-handed mode |
| Touchpad | Tracking speed, scrolling speed, natural scrolling, mouse button lock (hold 1 s to latch) |
| Input | Haptic feedback, keyboard buffer (type first, send with Return), send modifiers on tap |
| General | Volume buttons control the computer, tap sounds, auto-reconnect, remember connection code, keep screen on, lock portrait |
| Appearance | 8 trackpad backgrounds or a photo from your gallery |

## Troubleshooting

| Problem | Fix |
|---|---|
| Computer not listed | Same Wi-Fi network? Synco running on the computer? Tap **Refresh**, or **+** and type the IP. Guest or office Wi-Fi often blocks devices from seeing each other. |
| "That code didn't match" | Check the code in Synco Preferences on the computer. "Generate New Code" invalidates old codes. |
| Pointer doesn't move (Mac) | The phone shows a warning: allow Synco under System Settings → Privacy & Security → Accessibility on the Mac. |
| Bluetooth list empty | Turn Bluetooth on for both devices and allow the Bluetooth permission. On Windows the adapter must support the LE peripheral role. |
| Scan QR Code unavailable | The scanner uses Google Play services. Type the IP address instead. |

## Build from source

**Needs** Android Studio (or JDK 17+) and the Android SDK with platform 37.

```bash
cd android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # macOS example
./gradlew installDebug        # build + install on a USB-connected phone
./gradlew assembleRelease     # → app/build/outputs/apk/release/app-release.apk
```

Or open the `android/` folder in Android Studio and press **Run**.

### Release signing

Release builds are signed with the key described in `android/keystore.properties`:

```properties
storeFile=synco-release.jks
storePassword=…
keyAlias=synco
keyPassword=…
```

Both files are git-ignored. **Back them up.** An update must be signed with the same key to install over an existing app. Without `keystore.properties`, release builds use the debug key, so anyone can still build the project.

## Project structure

```
app/src/main/java/com/synco/app/
├── MainActivity.kt          Navigation, keep-screen-on, volume buttons
├── SyncoApplication.kt      App entry: settings + connection
├── data/Settings.kt         All preferences (SharedPreferences + Compose state)
├── net/
│   ├── Protocol.kt          Ports, UUIDs, message builder, QR parsing
│   ├── Transport.kt         Wi-Fi (TCP) and Bluetooth LE (GATT client) transports
│   ├── RemoteClient.kt      Connection state, auth, reconnect, move/scroll coalescing
│   └── Discovery.kt         NSD/Bonjour + subnet scan + BLE scan
└── ui/
    ├── Theme.kt             Palette, Inter typography, shapes, haptics
    ├── ConnectScreen.kt     Computer list, add by IP / QR, code dialog
    ├── ControlScreen.kt     Top bar, mouse buttons, toolbar, panel host
    ├── Touchpad.kt          Trackpad gestures, scroll strip, gyro mouse
    ├── SettingsScreen.kt
    ├── Wallpaper.kt
    └── panels/              Media, Apps, Web, Keyboard, Fn, Ctrl, Power, Clipboard
```
