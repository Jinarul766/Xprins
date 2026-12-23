# CineVault — Build, Testing & Maintenance Guide

## 1. Architecture Overview
- **UI**: Native Jetpack Compose + Material Design 3 dark obsidian cinema theme (`Outfit` + `Plus Jakarta Sans`).
- **Media Playback**: AndroidX Media3 ExoPlayer with HLS (`.m3u8`) and MP4 streaming, 360p/480p/720p/1080p quality switching, WebVTT/CC subtitles, audio track picker, playback speed control, portrait/landscape immersive toggle, and resume playback.
- **Persistence**: Offline-first Room cache (`cached_movies`, `cached_categories`, `watchlist_items`, `watch_history`, `search_history`) paired with Cloud Firestore (`movies`, `categories`, `users/{uid}/watchlist`, `users/{uid}/history`, `admins`).
- **Auth & Security**: Zero forced sign-in for viewers; optional Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) for cloud sync and Admin Studio access. All URLs enforce `https://`, and Firestore rules enforce zero-trust validation and per-user isolation.

## 2. Build & Install
```bash
# Debug APK
./gradlew :app:assembleDebug

# Local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Firestore Security Rules tests (requires Firestore emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## 3. Legal Streaming Sources
All starter catalog entries use open-licensed Creative Commons films (Blender Foundation) and public adaptive HLS/MP4 demo streams (Apple, Mux, Google sample buckets). Administrators can add additional licensed HTTPS streams or self-hosted HLS manifests from **Admin Studio**.

## 4. Maintenance & Update Strategy
No production app is ever completely bug-free or permanently finished; keep CineVault reliable with a regular cadence:
1. **Quarterly dependency & security updates**: Bump Media3, Firebase BoM, Compose BoM, and AndroidX Credential Manager as new security patches ship.
2. **Stream health checks**: Periodically validate HTTPS stream, trailer, subtitle, and poster URLs via Admin Studio and toggle broken entries to *Hidden* until replaced.
3. **Database rules verification**: Re-run `firestore.test.js` before deploying any change to `firestore.rules`.
4. **Telemetry & crash triage**: Monitor Android Vitals (ANR/crash rates), playback error codes (`PlaybackException.errorCodeName`), and Firestore permission logs (`FirestoreError`).
5. **Staged releases**: Roll out updates via internal testing → closed testing → 10% / 50% / 100% production rollout.
