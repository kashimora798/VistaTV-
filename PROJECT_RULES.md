# Vista TV Project Rules

## Version Freeze & Single-APK Rule
- **Do NOT bump `versionName` or `versionCode`** on bug fixes, refactors, diagnostics, or feature iteration prompts.
- **Only change `versionName` or `versionCode`** when the user explicitly says **"bump version to X"** or **"prepare release X"**.
- **Single source of truth:** `app/build.gradle.kts` (`defaultConfig.versionName` / `defaultConfig.versionCode`). All UI labels, About rows, feedback metadata, and OTA update comparisons must read from `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE`.
- **Single debug APK output:** Always overwrite `APK_DOWNLOAD/app-debug.apk` (do NOT create `VistaTV1.x.x.apk` copies).

## Current Frozen Version
- `versionName = "1.3.6"`
- `versionCode = 19`
- Aligned with live OTA config: `https://api.npoint.io/51a10f5f94eb100f42b7`
