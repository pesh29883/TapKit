# TapKit

Personal Android auto clicker for Android 11 and newer. The latest signed file is **TapKit-1.1.apk**. The original **TapKit.apk** and review draft refer to 1.0.

## Set up once

1. Copy the APK to your phone and open it to install. Open TapKit and choose **Enable TapKit → Accessibility**.
2. On a POCO, look under **Downloaded apps → TapKit**. Enable the service and return to TapKit. The exact menus vary by HyperOS version.
3. If Android blocks the switch, see [Google's restricted settings guide](https://support.google.com/android/answer/12623953?hl=en). Review the app and the permission before allowing restricted settings in App info. Only grant this to an APK you trust.

## Try it first

1. Leave **Together**, **250 ms**, and **Auto-pause on touch** selected. Tap **Show controls**. Press **+** once and drag both circles into the practice pad.
2. Press **▶**. The circles disappear and the pad should show **Most at once 2**. Press and hold a different spot on the pad. Your touch adds one contact, then the count should stay steady until you lift your finger.
3. Touch the **red square** to stop. Switch to your intended app, drag the targets into place, and start again. Stop before navigating away. TapKit has no knowledge of which app is under the targets.
4. Use **−** to remove the last target. Move the bar with its dotted grip. **×** closes the overlay. Positions are saved for portrait and landscape separately. Turning the screen off closes the controls. Rotating stops playback.
5. Tap the interval to enter 50–60,000 ms. **Together** sends 1–10 simultaneous contacts per interval. **In order** sends one contact per interval and loops. **Double tap** presses and releases one point twice before moving to the next. The pause between pairs is at least 350 ms. Choose a single target to repeat at one location.

## Checking gestures

The red stop button counts gesture completions reported by Android. A multi-finger gesture counts as one completion. A double-tap takes two. **Paused** means TapKit is waiting for a release event. Tap the red button to stop if the message persists after release.

The practice pad counts all initial contacts, tracks cancellations, and uses Android's gesture detector to count double-taps. The red counter cannot tell whether another app acted on a gesture. Try one target on the pad with **Double tap** to check that the double-tap count increases.

## Touch behavior

Auto-pause temporarily requests Android touch exploration with full-screen [touch pass-through](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#setTouchExplorationPassthroughRegion(int,%20android.graphics.Region)). It listens for interaction start and end events without reading window contents. It skips sending new gestures while a touch is active. If another service already uses touch exploration, TapKit asks you to switch off Auto-pause.

Android can [cancel a touch in progress](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#dispatchGesture(android.accessibilityservice.GestureDescription,%20android.accessibilityservice.AccessibilityService.GestureResultCallback,%20android.os.Handler)) when a gesture is dispatched. A simultaneous press or missing event can still interfere. If the test fails or touching feels different, press the red square or lock the phone. Turn off Auto-pause in TapKit and use the red square before interacting with the app. Use Play to resume. Disable TapKit in Accessibility to revoke access.

There is no network permission, microphone access, screen capture, or ad SDK. The app stores settings and target positions in local preferences.

## Development

Use JDK 17 or 21 and Android SDK 35. Set ANDROID_HOME to the installed SDK. Run `gradlew.bat testDebugUnitTest lintDebug assembleDebug` in PowerShell with the usual `.\` prefix. The debug build goes into `app/build/outputs/apk/debug`. The supplied personal APK uses the release build signed with this PC's Android development key. Keep the same signing key for updates. Use a separate private release key for publication.
