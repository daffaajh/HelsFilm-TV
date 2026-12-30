# HelsFilm TV (v1.04.01)

Dedicated Android TV / Set-Top Box client (`com.helsfilm.tv`) for HelsFilm, built with Compose Multiplatform and Media3 ExoPlayer.

## Features

- **10-Foot Obsidian Cinema UI**: Purpose-built D-pad focus navigation, Leanback launcher banner (`tv_banner`), full-screen TV layouts, and **EP BARU** badges on Watchlist series.
- **Remote TV Control & Active Status**: Receive instant Play/Pause, -10s/+10s, and Prev/Next Episode commands from HelsFilm Android's Mini Remote TV, and see what each paired device is currently playing.
- **Watch Party (Nonton Bareng)**: Join or host synchronized Watch Party rooms directly from the TV player settings.
- **HelsFilm Plus & Smart Downloads**: View account plan status (`HELSFILM PLUS` / `FREE`), redeem voucher codes (`HELS-XXXX-XXXX`) via D-pad, and enable **Smart Downloads (Wi-Fi)**. Normal streaming, subtitles, and single-episode downloads remain free for all plans.
- **Media3 ExoPlayer**: Parallel multi-source resolution discovery (Mobile BFF, TV BFF, Web & Mirrors), adaptive HLS & progressive MP4 playback, unified **Kualitas Video** selector, and 100ms-precision subtitle rendering.
- **In-App Auto-Update**: Automatic update check against `https://helsfilm-api.backend.nyc.boxd.sh/v1/updates/latest?platform=tv` with D-pad focusable dialog, HTTPS-only download, SHA-256 verification, and FileProvider APK installation.
- **Security Hardened**: TLS-only (`usesCleartextTraffic="false"`), system CA trust anchors only, encrypted token storage, and `allowBackup="false"`.

## Release CI

GitHub Actions (`.github/workflows/android-build.yml`) runs unit tests, builds the R8-minified release APK (`HelsFilm-TV-v1.04.01.apk`), computes its SHA-256 checksum, and publishes GitHub Release `v1.04.01`.
