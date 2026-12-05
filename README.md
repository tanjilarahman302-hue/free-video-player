# FREE VIDEO — Liquid Glass Media Player

**FREE VIDEO PLAYER** is a native Android media player built with **Kotlin**, **Jetpack Compose**, **Material 3**, **AndroidX Media3 ExoPlayer**, **MediaSession**, **Room**, and **DataStore Preferences**, styled with an iOS-inspired **Liquid Glass** design system.

## Key Capabilities
- **5 Liquid Glass Color Themes + Live Theme Editor**: Rose Glass (default), Ocean Glass, Violet Glass, Emerald Glass, and Midnight Glass with dark/light mode, adjustable blur radius, glass intensity, transparency, and custom accent color.
- **Local Media Library**: Zero-permission Android Photo Picker (`PickVisualMedia`), Storage Access Framework (`OpenDocumentTree`, `OpenMultipleDocuments`), and `MediaStore` discovery with search, sorting (name, date, size, duration), grid/list toggle, multi-select, favorites, details, rename, delete, and share.
- **Full Media3 Video Player**: Gestures (brightness, volume, double-tap seek), playback speed (`0.25x`–`2.0x`), aspect ratio (`Fit`, `Fill`, `Zoom`, `Stretch`), lock controls, Picture-in-Picture, sleep timer, audio track & video quality selection, and `.SRT`/`.VTT` + embedded subtitle customization (size, color, vertical position, sync delay).
- **Audio Player & Service**: Background playback via `MediaSessionService`, lock-screen & notification media controls, audio focus, Bluetooth/wired headset disconnect handling, and hardware `Equalizer` presets/bands.
- **Playlists, History & Privacy**: Room-backed playlists with item reordering, resume playback, watch history, Biometric/PIN App Lock, and Android Keystore AES-256-GCM Private Media Vault.
- **Localization**: Full English (`en`) and Bengali (`bn`) language support.
- **Network Playback**: HTTP & HTTPS progressive, HLS, and DASH streaming with buffering & retry handling, backed by an extensible `NetworkMediaSourceProvider` interface for future SMB/DLNA plugins.

## Build & Release Instructions

### 1. Debug APK
```bash
gradle :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### 2. Signed Release APK
Set your keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
gradle :app:assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

### 3. Android App Bundle (AAB) for Google Play
```bash
gradle :app:bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`

### 4. Run Unit & Robolectric Tests
```bash
gradle :app:testDebugUnitTest
```
