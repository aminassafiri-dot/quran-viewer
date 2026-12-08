# Quran Reader Android package

This is a **native Android WebView APK project**, not a Chrome-installed PWA. It embeds the original 604-page PDF, PDF.js, and supplied icons. It uses app-private Android SharedPreferences for reading progress, milestones, activity and GitHub settings. Clearing Chrome data does not touch this storage. **Clearing this app's data or uninstalling it does delete local progress**, so use GitHub backup first.

## Build in GitHub Actions
1. Create a **new repository** for this Android project, or upload the contents of this folder into a suitable Android source repository (not your private backup repo). Preserve the folder structure including `.github/workflows`.
2. In Actions, run **Build Quran Reader APK**. Download the `quran-reader-debug-apk` artifact and install the APK on Android. This is a debug build; its signing key changes between GitHub runners. For durable upgrades, configure a persistent release signing key before using this as your everyday app.
3. Your existing Chrome-installed PWA is **separate**. Its Chrome localStorage data is not migrated automatically. Record your current page and milestone log before moving, or implement a one-time export from the old PWA.

## GitHub backup setup
1. Create a **separate private** GitHub repo, e.g. `quran-reader-backup`.
2. Create a fine-grained GitHub personal access token limited to that repo, with **Contents: Read and write**. Keep it private.
3. In Quran Reader menu, enter GitHub owner, backup repo, token; check automatic backup; tap Save settings; then Back up now. Confirm `backup.json` appears in the private repo.
4. On another install, enter credentials and choose Restore. The app confirms before replacing local progress.

**Limitations:** Auto backup runs while the app is active after a short delay, not as an Android background job. Internet is required. Token is stored in app-private preferences but not encrypted at rest, and is excluded from backup JSON. Do not use a token with access to other repos. Backup uses GitHub's Contents API; each upload creates a commit. Statistics count forward sequential page turns from this version onward, not verified unique pages read. The older milestone log can show past milestones, but historical weekly page counts cannot be reconstructed reliably.

## Important verification
The JavaScript was syntax checked. The APK was **not compiled or tested on an Android device** in this environment. Confirm the build and PDF rendering on your phone. `android:allowBackup=false` intentionally disables Android Auto Backup.
