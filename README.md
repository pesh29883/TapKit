# TapKit

[![Android checks](https://github.com/pesh29883/TapKit/actions/workflows/android.yml/badge.svg)](https://github.com/pesh29883/TapKit/actions/workflows/android.yml)

TapKit is an offline Android auto clicker written in Kotlin. Place a circle over a point, press Play, and touch the red square to stop. Use the practice pad to check your settings before switching apps.

**Android 11 or later** · [Latest release](https://github.com/pesh29883/TapKit/releases/latest) · [Installation guide](docs/INSTALL.md) · [Version history](CHANGELOG.md)

## Install or update

1. **New install** — Open [Releases](https://github.com/pesh29883/TapKit/releases/latest) on your phone. Expand **Assets** and download the file ending in `.apk`. Open it and review the Android installation prompt. Keep Play Protect enabled.
2. **Existing install** — Stay on the same signing key. If you installed a development build from a PC, use [the same PC and development setup](docs/INSTALL.md#update-a-development-installation). The public APK has a different signature.
3. Open **TapKit → Enable TapKit**, read the disclosure and choose **Agree and open settings** if you consent. In the Android Accessibility menu, select **Downloaded apps** or **Installed apps**, find **TapKit**, and enable the service.
4. Return to TapKit. Select **Single**, set **Timer** to 30 seconds and tap **Show controls**. Drag target 1 onto the practice pad. Tap **▶** and look for the contact count to increase.
5. Hold a different spot on the pad. With Auto-pause on, the count should pause after your initial touch and resume when you release. Touch the red square to stop early.

If installation is blocked, see [troubleshooting](docs/INSTALL.md#troubleshooting). Google Play Protect may block a downloaded app that requests Accessibility.

## Choose a gesture

| Mode | What happens |
| --- | --- |
| Single | Repeats at target 1 and hides the other saved targets. |
| Together | Presses up to 10 points simultaneously in one gesture. |
| In order | Taps each numbered target once and loops back to 1. |
| Double tap | Presses and releases twice at one point, pauses, then advances. |

Intervals range from 50 to 60,000 ms. Double tap has a minimum 350 ms pause between pairs. The timer accepts 1 to 86,400 seconds, includes pauses and defaults to off. Enter 0 for no timer.

## Floating controls

| Control | Action |
| --- | --- |
| ▶ | Start at the saved targets. |
| Red square | Stop immediately on touch. The number counts gestures completed by Android. |
| + | Add a point. In Single mode, switch to Together and reveal saved points first. |
| − | Remove the last visible point, keeping at least one. |
| Dotted grip | Drag the toolbar away from your targets. |
| × | Close the overlay. Positions are saved separately for portrait and landscape. |

The practice pad counts contacts, simultaneous touches, cancellations and double-taps. A receiving app decides how to interpret a gesture. Android reporting a completed gesture does not establish that the other app acted on it.

## Permissions and safety

TapKit uses an Android Accessibility service for the overlay and gestures. Auto-pause temporarily requests touch exploration with [touch pass-through](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#setTouchExplorationPassthroughRegion(int,%20android.graphics.Region)) and listens for touch start and end events. Android can [cancel a touch in progress](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#dispatchGesture(android.accessibilityservice.GestureDescription,%20android.accessibilityservice.AccessibilityService.GestureResultCallback,%20android.os.Handler)). If touching feels different, stop playback and turn Auto-pause off.

**Stop before switching apps.** TapKit presses screen coordinates and cannot tell when the content underneath changes. Avoid payment, permission and other sensitive screens. Screen-off closes the overlay. Changing between portrait and landscape stops playback.

The service cannot retrieve window content. TapKit requests no network, microphone or screen capture permission. Settings and positions stay in local app storage. Disable TapKit in Accessibility to revoke access.

[Build, test and release](docs/DEVELOPMENT.md) · [Source for the Java 1.1 baseline](https://github.com/pesh29883/TapKit/tree/v1.1.0)
