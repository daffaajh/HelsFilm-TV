# HelsFilm TV (v1.02.00)

Dedicated Android TV / Set-Top Box client (`com.helsfilm.tv`) for HelsFilm, built with Compose Multiplatform and Media3 ExoPlayer.

## Features

- **10-Foot Obsidian Cinema UI**: Purpose-built D-pad focus navigation, Leanback launcher banner (`tv_banner`), and full-screen TV layouts.
- **HelsFilm Plus & Voucher Redeem**: View account plan status (`HELSFILM PLUS` / `FREE`), redeem voucher codes (`HELS-XXXX-XXXX`) via D-pad in TV Profile, and handle TV pairing plan rejection cleanly. Offline downloads remain unrestricted for all plans.
- **QR Onboarding & Pairing**: Passwordless TV sign-in via `helsfilm://pair` QR code scanned from HelsFilm Android, plus realtime session sync and remote playback handoff.
- **Media3 ExoPlayer**: Adaptive HLS & progressive MP4 playback, unified **Kualitas Video** selector (only real available qualities + Auto), and 100ms-precision subtitle rendering with D-pad sync controls (`-0.5s`, `-0.1s`, `+0.1s`, `+0.5s`, `Reset`).
- **In-App Auto-Update**: Automatic update check against `https://helsfilm-api.backend.nyc.boxd.sh/v1/updates/latest?platform=tv` with D-pad focusable dialog, HTTPS-only download, SHA-256 verification, and FileProvider APK installation.
- **Security Hardened**: TLS-only (`usesCleartextTraffic="false"`), system CA trust anchors only, encrypted token storage, and `allowBackup="false"`.

## Release CI

GitHub Actions (`.github/workflows/android-build.yml`) runs unit tests, builds the R8-minified release APK (`HelsFilm-TV-v1.02.00.apk`), computes its SHA-256 checksum, and publishes GitHub Release `v1.02.00`.
