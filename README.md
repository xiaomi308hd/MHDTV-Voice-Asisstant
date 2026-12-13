# MiTV – Vietnamese voice assistant prototype

- Android application ID / namespace: `com.mhd.tivi`
- Reference APKs inspected: `vietmitv.apk` (reference behavior) and `mitv.apk` (target app)
- Initial prototype: TV remote assistant-key interception through an AccessibilityService, a bottom-edge voice panel, and Android `SpeechRecognizer` configured for `vi-VN`.

## What was observed in VietMiTV

Static DEX string inspection found these implementation identifiers in the supplied VietMiTV APK:

- `com.vxm.voiceassist.VoiceAccessibilityService`
- `com.vxm.voiceassist.VoiceOverlayService`
- `com.vxm.voiceassist.AssistTrampolineActivity`
- Android `SpeechRecognizer` / `RecognitionListener`
- Log text indicating Accessibility key-event filtering
- Shell command strings referring to the Android `ASSISTANT` role and Katniss package

These are observations from APK strings, not proof of the full runtime flow. The prototype intentionally implements the general Android pattern rather than copying VietMiTV's proprietary code.

## Important migration limitation

The supplied MiTV file is an APK, not its Android Studio source project. This repository is therefore a clean migration/prototype scaffold, **not yet a rebuilt copy of the existing MiTV application**. Existing IPTV screens, playlist parsing, player logic, assets, and settings must be ported from the original source (or carefully recovered from the APK) before replacing the installed app.

## Build with GitHub Actions

The workflow at `.github/workflows/android-build.yml` builds the debug APK automatically when code is pushed to `main` or `master`, on pull requests targeting those branches, or when started manually.

To run it manually: open the repository on GitHub → **Actions** → **Android APK Build** → **Run workflow**. After a successful run, open the workflow run and download the **MiTV-debug-apk** artifact. The APK inside is `app-debug.apk`.

The workflow uses JDK 17, Android SDK, and Gradle 8.9. The Android Gradle Plugin is pinned to 8.7.3 in the project.

## Local build

Open this folder in Android Studio with JDK 17 and Android SDK 35, then build the `app` debug variant.

## Device setup / test

1. Install the debug APK.
2. Grant microphone permission.
3. Enable **MiTV – Bắt phím micro** in Accessibility settings.
4. Press the remote's Assistant / microphone key.
5. Verify whether the remote emits `KEYCODE_ASSIST` or `KEYCODE_VOICE_ASSIST` on the target Xiaomi firmware.

Some TV firmware routes the microphone key directly to the system assistant before Accessibility receives it. If neither key event arrives, the next step is to register MiTV as the system Assistant where the firmware permits it, then test the remote's long-press/short-press behavior. Do not disable Katniss during initial testing; first verify the new route independently.

## Compatibility notes

- Key-event delivery depends on the remote, Android version, and OEM firmware.
- The system speech recognition provider must support Vietnamese (`vi-VN`). `SpeechRecognizer` does not itself provide a speech engine.
- The prototype currently displays recognized text only. Channel/app command routing and the existing MiTV UI are TODOs pending source migration.
