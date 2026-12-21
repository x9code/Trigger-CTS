# Trigger CTS

Open Google's Circle to Search from Quick Settings, a double press of Volume Down, two taps on the back of your phone, or a shake. No root or drawing overlay required.

**[Download the latest signed APK](https://github.com/x9code/Trigger-CTS/releases/latest)** · [Source license](LICENSE)

<p>
  <img src="docs/light.png" width="265" alt="Light theme showing all three shortcuts enabled and both sensitivity settings on Low">
  <img src="docs/dark.png" width="265" alt="Trigger CTS in dark mode">
</p>

## Getting started

1. Check that the usual long press already opens Circle to Search. Install the APK from Releases on Android 9 or later.
2. Open Trigger CTS and tap **Test trigger**. Try circling text when Google appears. A short haptic click means Android accepted the request, subject to device settings. Only the Google overlay confirms it opened.
3. Add **Circle Search** in the Quick Settings editor. On Android 13 and later you can also use **Add tile** in the app.
4. Try one shortcut at a time with your phone unlocked. The last request appears at the bottom of the screen.
5. With the Trigger CTS Accessibility service enabled, repeat the same shortcut to close Circle to Search. Wait about a second between motion gestures. The app sends Back only after recognizing Google's LensientActivity window. If your Google app uses a different window, dismiss search manually. Quick Settings dismissal requires Android 12 or later.

| Shortcut | How to use it |
| --- | --- |
| Volume Down | Enable **Trigger CTS volume shortcut** in Accessibility, then turn on the switch in the app. Press twice within 350 ms. A single press lowers volume after that delay. Calls and locked screens keep normal controls. |
| Back tap | Tap the back twice about a quarter second apart. A thick case can dampen taps. |
| Shake | Move the phone side to side with two quick reversals while keeping a firm grip. |

Both motion shortcuts start on **Low** sensitivity. Increase each separately if deliberate movements are missed. Impacts can still resemble a tap. If an unexpected search opens, check the last request to see which shortcut fired.

## Auto-start

Enabling a shortcut also enables automatic startup. After a reboot, unlock the phone once. Trigger CTS restores enabled shortcuts without opening the app. It also restores them after an app update. Volume Down still requires Accessibility. Keep active is on by default. It keeps the foreground service running even with all three shortcuts off. Disable it to run the service only when shortcuts need it.

## Permissions and privacy

- Volume shortcuts and repeat-to-close use the same optional Accessibility service. It filters Volume Down when enabled and checks window package and class during a search to detect the Google overlay. It does not request window contents or record keys or window history.
- A foreground service keeps enabled shortcuts active when you leave the app or swipe it from Recents. Only Back tap and Shake sample the accelerometer, and only while unlocked. Turn off Keep active and all three shortcuts to stop the foreground service.
- If shortcuts stop after swiping the app away, check that Android allows background activity for Trigger CTS and that Accessibility is still enabled for Volume Down. Some phones restrict background apps even with a foreground service. If your phone has an Auto-start setting, allow it for Trigger CTS. After a force stop, open Trigger CTS again.
- Vibration provides touch feedback. Trigger CTS stores preferences and the last request locally, without a network permission or screen capture. Google handles the search itself.

## Payment apps

If a payment app flags Trigger CTS, choose **Turn off access for payments** under Volume Down and confirm. This turns off the Trigger CTS Accessibility service in Android. Turning off only the Volume Down switch leaves that service enabled.

Wait for the app to show **Accessibility is off**, then reopen the payment app. Quick Settings, back tap, shake and Keep active remain available. To resume Volume Down and repeat-to-close, manually re-enable Trigger CTS in Android Accessibility settings. The app remembers your Volume Down preference.

If your phone offers **Hold volume keys** under the Trigger CTS accessibility shortcut, you can use that system shortcut to switch access off and back on. Double-press Volume Down opens search only while access is enabled.

## Build and test

Use JDK 17, Android SDK platform 36 and build tools 35.0.0. Set `ANDROID_HOME` or configure `sdk.dir` in local.properties.

```sh
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

Use `gradlew.bat` on Windows. APKs are under `app/build/outputs/apk/`. Local debug builds and published releases use different signing keys. Switching between them requires uninstalling first, which clears settings. The release task produces an unsigned APK for signing with Android SDK apksigner.

Release certificate SHA-256

```text
7a8430116244f414061836abd322190856d4cc4b68d4747c6987a04d66b4b6cd
```

### Check shortcuts after closing the app

1. Enable only Volume Down with Accessibility connected. Return Home, open another app and double-press Volume Down. Dismiss search, swipe Trigger CTS away from Recents and repeat without reopening Trigger CTS.
2. Repeat with only Back tap, then only Shake, with Trigger CTS Accessibility disabled. Each gesture should still open search after task removal.
3. Enable all three shortcuts and swipe the app away again. Lock the phone, then unlock it. Check that each shortcut works again and that a single Volume Down press lowers the volume once.
4. Restart the phone and unlock it without opening Trigger CTS. Check each enabled shortcut. Install an update with the same signing key and repeat the check.
5. Turn off all three shortcuts with Keep active on. Verify the service stays active, then turn off Keep active. Verify that the foreground service stops and that none of the three shortcuts opens search. Reboot and unlock again to verify the service stays off.

## Compatibility and credits

The app uses a private voice interaction interface. Device software and Google app updates can change or block it. No system setting is modified by the trigger.

The request code adapts [RealCTS NativeCircleTrigger](https://github.com/itzSNSR/RealCTS/blob/main/app/src/main/java/com/realcts/app/NativeCircleTrigger.java), derived from [CTSLauncher](https://github.com/chenxiaolong/CTSLauncher) and [MiCTS](https://github.com/parallelcc/MiCTS). Distributed under GPL-3.0-only, see LICENSE.
