# OldGamePlayers — Native alpha 01

Independent Android rewrite. No WebView, no browser, no network permission. The iPhone Web/PWA is unchanged.

## Current prototype
- GBA only; mGBA 0.10.5, MPL-2.0, built from upstream source using Android NDK.
- ARM64, ARMv7, x86-64.
- Native Java UI; C++ libretro bridge; Android hardware SurfaceView canvas; native AudioTrack; frame-rate diagnostic.
- Device category: TV via Android UI mode, tablet via smallest width >=600dp, phone otherwise.
- File picker imports personal .gba files, no ROM or BIOS distributed. SHA-256 deduplication.
- Touch and physical gamepad buttons; TV navigation and separate native game surface.
- Private local SRAM, periodic atomic writes. No instant states, export/import, Cloud, or other console cores in this prototype.
- Separate Android application ID: com.oldgameplayers.nativealpha. Existing app and saves remain untouched. Re-import a test ROM; do not uninstall the older app.

## Build
Java 17, Gradle 8.9, Android SDK 35, NDK 26.3.11579264, CMake 3.22.1.
From native-android: bash scripts/fetch-core.sh && gradle :app:assembleDebug
The build packages upstream license and source reference in assets. See https://github.com/mgba-emu/mgba/tree/0.10.5.
Debug APK is for testing only; CI debug signing can change. Stable signing and migration are required before public release.

## Validation
Compilation, installation, frame pacing, audio, input, GBA save persistence, lifecycle and TV picker availability must be verified. Target cadence about 59.7 emulated frames/s, not a measured result yet. Test with personal ROMs.
