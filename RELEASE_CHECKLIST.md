# Vista TV Standing Release Checklist

Apply this checklist on **every** release / APK update:

1. **Bump App Version:** Increment `versionCode` and update `versionName` in `app/build.gradle.kts`. Keep the in-app version display (`Settings → About`) and `CURRENT_RELEASE_CHANGELOG` in `AppUpdateManager.kt` synced with `BuildConfig.VERSION_NAME` / `BuildConfig.VERSION_CODE`.
2. **Remote Update Config JSON:** Host your JSON (for example on `npoint.io`) matching `UPDATE_CONFIG_URL` in `app/src/main/java/com/example/data/update/AppUpdateManager.kt`:
   ```json
   {
     "version": "1.1.0",
     "versionCode": 2,
     "apkUrl": "https://your-direct-apk-link/vista-tv.apk",
     "changelog": ["Bullet 1", "Bullet 2", "Bullet 3"],
     "forceUpdate": false
   }
   ```
3. **Verify Build & Tests:** Run `compile_applet` and relevant unit tests with zero compilation errors.
4. **Clean APK Repack (< 32 MiB):** Delete `app/build/outputs/apk/debug/app-debug.apk`, run `./gradlew :app:assembleDebug --max-workers=1`, copy to `.build-outputs/app-debug.apk`, and confirm identical SHA-256 and size `< 33,554,432` bytes across all 4 outputs:
   - `app/build/outputs/apk/debug/app-debug.apk`
   - `.build-outputs/app-debug.apk`
   - `APK_DOWNLOAD/vistaTV.apk`
   - `APK_DOWNLOAD/app-debug.apk`
5. **Report Release Summary:** Always output the bumped release version (`vX.Y.Z` / build number), the working APK download path/link, APK size & SHA-256, and concise verification checkpoints.
