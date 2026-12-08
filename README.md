<p align="center">
  <img src="logo.webp" height="128">
</p>
<h1 align="center">SRVideo</h1>
<p align="center">Video Player</p>

<p align="center">
  <img src="https://img.shields.io/badge/License-GPLv3-blue.svg">
  <img src="https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84.svg">
  <img src="https://img.shields.io/badge/APK%20Size-%3C%202%20MB-informational.svg">
  <a href="https://github.com/Sanggi18/Video-Player/actions/workflows/android.yml"><img src="https://github.com/Sanggi18/Video-Player/actions/workflows/android.yml/badge.svg"></a>
</p>

A lightweight, fast, and ad-free local video player for Android built with **Jetpack Compose** and **Media3 ExoPlayer**.

Clean Material 3 flat UI, release APK under 2 MB, zero trackers, and designed for smooth everyday playback.

---

## Screenshots

![Player](screenshots/player.webp)

### App Screenshots

<p align="center">
  <img src="screenshots/home.webp" width="24%">
  <img src="screenshots/settings.webp" width="24%">
  <img src="screenshots/vault.webp" width="24%">
  <img src="screenshots/sort.webp" width="24%">
</p>

---

## Features

- **Ultra-Lightweight (< 2 MB)** — Pure Kotlin + Jetpack Compose with a 3-tier thumbnail cache and ~1.8 MB release APK size.
- **Smooth Playback Engine** — Powered by AndroidX Media3 ExoPlayer with VSync-synced scrubbing, pause-while-seeking, double-tap/swipe seek, playback speed control, and Fit / Crop / Stretch aspect modes.
- **Gesture Controls** — Swipe for brightness (`0%–100%` manual or auto) and volume, slide-to-unlock screen lock, and Picture-in-Picture (PiP).
- **Clean Soft Subtitles** — Transparent text with subtle drop-shadow glow (no bulky black box) plus customizable font size (`15sp–40sp`) with live preview in Settings.
- **Night Mode & Minimal HUD** — Built-in screen dimmer for late-night viewing, plus optional fullscreen Clock/Battery and Playback Time overlays.
- **Folder Encryption (Vault)** — Lock private folders with a PIN, 3×3 Pattern, or system Fingerprint, with an option to hide locked folders from the home screen.
- **Flexible Browsing** — Instant search, compact Sort & View popup (Title, Date, Size · Ascending/Descending · Grid/List), `.nomedia` & hidden folder toggles, plus Rename, Info, Delete, and Share.
- **Themes & Languages** — Follow System, Light, Dark, and pure **AMOLED** themes. Available in English and Bahasa Indonesia.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3, edge-to-edge)
- **Media:** AndroidX Media3 ExoPlayer
- **Min SDK:** Android 7.0 (API 24) · **Target SDK:** Android 16 (API 36)

---

## Download

Grab the latest release APK from the [Releases](https://github.com/Sanggi18/Video-Player/releases) page:

| APK | For |
| --- | --- |
| `SRVideo-arm64-v8a-release.apk` | Most modern Android devices (Recommended) |
| `SRVideo-armeabi-v7a-release.apk` | Older 32-bit ARM devices |
| `SRVideo-universal-release.apk` | Works on all architectures |

---

## Build from Source

```bash
git clone https://github.com/Sanggi18/Video-Player.git
cd Video-Player
./gradlew assembleDebug
```

Every push to `main` is also built automatically by [GitHub Actions](https://github.com/Sanggi18/Video-Player/actions/workflows/android.yml) — the debug APKs are available as build artifacts there.

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.
