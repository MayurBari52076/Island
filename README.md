# Island
Also tap "allow notification access" in the app (needed for media, calls, timers and alerts).
## Build the APK
1. Create a **private** GitHub repository and upload everything in this folder, including the hidden `.github` folder.
2. In Settings → Secrets and variables → Actions, add `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` from your signing-secrets file.
3. Open Actions → APK → Run workflow, then download `island-debug` and unzip it.

## Install
1. Enable USB debugging, then run `adb install -r app-debug.apk`.
2. Open Island and tap the accessibility button.
3. If the switch is blocked: App info → ⋮ → Allow restricted settings, then try again.
4. Android 17 Advanced Protection can block accessibility services that are not accessibility tools. If so, you have to turn it off to use this app.
5. Exempt the app from battery optimisation.

## Troubleshooting
- No pill: check "Show island" is on, and switch the service off and on.
- Misaligned: turn on the calibration outline and adjust the sliders.
- Build fails: send the first error in the Actions log to your coding agent.
