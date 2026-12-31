# Trigger CTS

Open Google's Circle to Search from Quick Settings, a double press of Volume Down, two taps on the back of your phone, or a shake. No root or drawing overlay required.

**[Stable APK](https://github.com/x9code/Trigger-CTS/releases/latest)** · [1.0.7 preview](https://github.com/x9code/Trigger-CTS/releases/tag/v1.0.7-preview) · [Source license](LICENSE)

**Which download should I use?** The stable APK uses the original release certificate. The test-signed preview installs alongside stable and can update matching previews from 1.0.5 through 1.0.8 without clearing settings. If both apps are installed, enable shortcuts in only one. The instructions and screenshots below describe the 1.0.9 preview build from this source tree.

<p>
  <img src="docs/light.png" width="245" alt="Preview setup with Try search, Add tile and Set up Volume Down">
  <img src="docs/dark.png" width="245" alt="Back tap and Shake with separate sensitivity sliders in dark mode">
  <img src="docs/background.png" width="245" alt="Background settings and autostart guidance on Redmi">
</p>

*Android 17 renders showing example shortcut and service states.*

## Getting started

1. Check that the usual long press already opens Circle to Search. Install the APK from Releases on Android 9 or later.
2. Open Trigger CTS and tap **Try search**. Try circling text when Google appears. A short haptic click means Android accepted the request, subject to device settings. Only the Google overlay confirms it opened.
3. Add **CTS Preview** (or **Circle Search** in stable) in the Quick Settings editor. On Android 13 and later you can also use **Add tile** in the app.
4. Try one shortcut at a time with your phone unlocked. The last request appears at the bottom of the screen.
5. Tap **Close with a shortcut** and enable the matching Trigger CTS service in Android Accessibility. Any enabled search shortcut can now close an active search, including the shortcut that opened it. A shake can close a search opened by Back tap, for example. Wait about a second between motion gestures. The Volume Down switch can stay off.

| Shortcut | How to use it |
| --- | --- |
| Volume Down | Tap **Set up** next to **Volume Down**. Allow the matching service in Android Accessibility, then return and turn on the switch. Press twice within 350 ms. A single press lowers volume after that delay. Calls and locked screens keep normal controls. |
| Back tap | Tap the back twice about a quarter second apart. A thick case can dampen taps. |
| Shake | Move the phone side to side with two quick reversals while keeping a firm grip. |

Turn on **Back tap** or **Shake**. Choose **Search** or **Screenshot** for each gesture. Both default to Search. Screenshots require the Trigger CTS Accessibility service, even if Volume Down is off. Android saves screenshots and may block them in protected apps. A gesture set to Screenshot never opens or closes search.

Use the sensitivity slider under each gesture. Drag right to detect lighter movements or left to reduce accidental triggers. On supported phones, you’ll feel light ticks while dragging and a firmer tap at either end. These follow your phone’s touch feedback settings. The app saves each value independently when you let go. The old Low, Medium and High settings carry over as 0%, 50% and 100%. At 0% the gesture still works. Use its switch to turn it off. Impacts can still resemble a tap. If an unexpected search opens, check the last request to see which shortcut fired.

## Auto-start

Open Trigger CTS once after installing it. **Keep active** is on by default. It asks Android to run the foreground service even when all shortcuts are off. After a reboot, unlock once. Trigger CTS requests startup in the background after that first unlock and after an app update. With Keep active off, enabled shortcuts still request startup when needed. Volume Down requires the Accessibility service to be connected.

### If shortcuts stop working

Open **Background settings** from the main screen.

1. On Redmi, Xiaomi or POCO, choose **Background autostart** and allow the app. If the button cannot open that screen, look under **Settings → Apps → Permissions → Background autostart**. Also choose **Battery saver → No restrictions** in App settings. Some HyperOS versions offer a padlock in Recents to prevent clearing the app.
2. Check **Automatic recovery** for Android background restrictions. If the app offers **Battery optimization**, choose **All apps → Trigger CTS → Don’t optimize** to allow the backup restart check. This can increase battery use. HyperOS autostart and Android battery optimization are separate controls.
3. **Service notification** lets you see the service timer without opening Trigger CTS. Notification permission is optional. Android 13 and later also have an **Active apps** list. The timer measures the current service run. The last process exit, when available on Android 11+, is Android’s report about a previous process and may be unrelated to a missed shortcut.
4. Tap the **CTS Preview** tile to open search and request a fresh start of enabled shortcuts. If Volume Down alone still fails, check the matching volume shortcut in Accessibility. Only you can grant that access.

Android normally handles sticky service restarts. With Keep active on and background starts permitted, Trigger CTS also schedules a backup check at a 15-minute interval. Android can delay or skip it. On Android 12+ this check requires a battery optimization exemption. The check skips a running service and cancels itself after a reported user stop, crash or unresponsive app. After pressing **Stop** in Active apps or force-stopping the app, open Trigger CTS again. No app can guarantee uninterrupted operation under every device power policy.

## Permissions and privacy

- Requesting screenshots, closing search and detecting Volume Down use the same optional Accessibility service. On Android 14 and later it listens for Google app window changes to recognize Circle to Search even when opened with a system long press. On older versions it tracks searches started by Trigger CTS. During a search it checks window identity to stop tracking when you switch apps. It cannot read screen contents and does not store keystrokes or window history.
- A foreground service keeps enabled shortcuts active when you leave the app or swipe it from Recents. Only Back tap and Shake sample the accelerometer, and only while unlocked. Turn off Keep active and all three shortcuts to stop the foreground service.
- Notification access is optional and only displays the ongoing service notification. Turning off Keep active cancels the scheduled backup check.
- Vibration provides touch feedback. Trigger CTS stores preferences and the last request locally and has no network permission. Google handles search. Android handles screenshots and does not send the image to Trigger CTS.

## Payment apps

If a payment app flags Trigger CTS, tap **Manage access** under Volume Down, then **Turn off access for payments**. This turns off the Trigger CTS Accessibility service in Android. Turning off only the Volume Down switch leaves that service enabled.

Wait for **Set up** to reappear and check that the service is off in Android Accessibility, then reopen the payment app. Quick Settings, gestures assigned to Search and Keep active remain available. To resume Volume Down, screenshot gestures and closing search with shortcuts, manually re-enable Trigger CTS in Android Accessibility settings. The app remembers your Volume Down preference.

If your phone offers **Hold volume keys** under the Trigger CTS accessibility shortcut, you can use that system shortcut to switch access off and back on. Double-press Volume Down opens search only while access is enabled.

## Build and test

Use JDK 17, Android SDK platform 36 and build tools 35.0.0. Set `ANDROID_HOME` or configure `sdk.dir` in local.properties.

```sh
./gradlew testDebugUnitTest testPreviewUnitTest lintRelease lintPreview assemblePreview assembleRelease
```

Use `gradlew.bat` on Windows. APKs are under `app/build/outputs/apk/`.

- `assemblePreview` builds the non-debuggable `dev.circle.trigger.preview` package with the local test key. A locally generated key cannot update a published preview signed with a different key.
- `assembleRelease` builds the unsigned `dev.circle.trigger` APK. Sign it with the original release key using Android SDK `apksigner` and verify the certificate below before distributing an update. Keep signing material out of the repository.

For the optional Android 17 tests, run Gradle with JDK 21. Robolectric downloads the Android runtime on first use.

```sh
./gradlew -PandroidRuntimeTests -Pandroid.useAndroidX=true testPreviewUnitTest testReleaseUnitTest
```

These tests exercise startup and recovery, the tile launch, settings and permission flows. Verify the Google overlay, physical buttons and manufacturer-specific power settings on a phone before promoting a release.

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
6. With Keep active on, enable the battery exemption and check that only one periodic job is scheduled. Disable Keep active and verify the job is removed. Re-enable it, then use **Stop** in Active apps. Check that the recovery job respects the stop. Open Trigger CTS again to resume.
7. After a period of inactivity, check Active apps before opening Trigger CTS. Try a gesture, tap the tile and try again. Compare the service timer and the last process exit time to the time shortcuts stopped responding.
8. Open search from the home screen with a gesture, dismiss it, then use the tile on the same screen. Compare the area behind the clock and battery indicators. The tile should leave the status bar unchanged as Control Centre closes. Repeat with Accessibility off.
9. With Accessibility enabled, test opening and closing with the same shortcut and then with a different one. Open search, dismiss it manually and check that the next shortcut opens search again. While the tile is closing Control Centre, switching apps or locking the screen must cancel any pending Back action.
10. Set Back tap to Screenshot and Shake to Search. Take a screenshot, then shake to open search and shake again to dismiss it. Swap the actions and repeat. Disable Accessibility and verify a screenshot gesture cannot open search instead.

## Compatibility and credits

The app uses a private voice interaction interface. Device software and Google app updates can change or block it. No system setting is modified by the trigger. Closing requires Android to report Google’s LensientActivity window. If your Google app uses a different window or Control Centre does not report the return to search, dismiss it manually.

The request code adapts [RealCTS NativeCircleTrigger](https://github.com/itzSNSR/RealCTS/blob/main/app/src/main/java/com/realcts/app/NativeCircleTrigger.java), derived from [CTSLauncher](https://github.com/chenxiaolong/CTSLauncher) and [MiCTS](https://github.com/parallelcc/MiCTS). Distributed under GPL-3.0-only, see LICENSE.
