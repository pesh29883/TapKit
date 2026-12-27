# Install TapKit on Android

TapKit requires Android 11 or later. The app ID is `local.tapkit`. Choose the instructions that match how you installed it.

## Install from GitHub

1. On the phone, open the [latest TapKit release](https://github.com/pesh29883/TapKit/releases/latest).
2. Expand **Assets**. Download the versioned APK. The source archives contain code and the `.sha256` file contains a checksum.
3. To check the download on Windows, run `Get-FileHash .\TapKit-1.2.0.apk -Algorithm SHA256` in the download folder. Substitute the actual filename. Compare the result with the release checksum.
4. Open the downloaded APK and review the installer. If Android asks whether the app you used to open the file may install apps, grant that permission only if you trust the source. You can revoke it afterward. See [Xiaomi's installation guidance](https://www.mi.com/ph/support/faq/details/KA-06974/).
5. Choose **Install** and then **Open**. If Play Protect blocks the app, stop and see [troubleshooting](#troubleshooting).
6. Complete [first launch](#first-launch).

## Update a development installation

Use this path for a previous build installed by `Test-TapKit.cmd`. A development APK is signed by the Android debug key on the PC where it was built. Keep that same Windows profile and key. Android will reject a different signing certificate over the existing installation.

1. On the original Windows PC, open the TapKit project. If it is already a Git checkout, use `git pull --ff-only` to get the latest committed source. If you already have the current version, skip this step.
2. Unlock the phone and connect a USB data cable. For local development, open **Developer options → USB debugging**. On some POCO phones, Developer options is under **Additional settings**. See [Xiaomi's guide](https://www.mi.com/global/support/faq/details/KA-168765/) and [Android device testing](https://developer.android.com/studio/run/device).
3. Approve the debugging prompt only for your own PC. Connect only one USB Android device.
4. Double-click `Test-TapKit.cmd` in the project root. It builds the debug APK and runs the unit tests. The first build needs internet access for dependencies. For tool setup, see [Development](DEVELOPMENT.md).
5. Verify the displayed phone model and press **Y** to confirm. The script requests an in-place update. It does not uninstall TapKit or clear settings.
6. Open TapKit and check the version at the bottom. Check Accessibility again if it says **Set up**. Disable USB debugging when finished.

## First launch

1. Open TapKit. Select **Enable TapKit** and read what the service can do. To continue, press **Agree and open settings**.
2. In **Accessibility**, look under **Downloaded apps** or **Installed apps**. Select **TapKit**, read the Android prompt and enable the service if you consent.
3. Return to TapKit. The badge should say **Ready**. Select **Single** if you only need one point. Upgrades retain the previous mode.
4. Set the interval to 250 ms. Set the timer to 30 seconds for the first test. Select **Show controls**.
5. Drag circle 1 onto the practice pad. Tap **▶**. Watch the count and hold a second spot to test Auto-pause. Tap the red square to stop. Use **×** to close the floating controls.
6. To use TapKit elsewhere, stop first, switch apps and position the markers before starting again. Test with harmless targets.

## Updating a GitHub release

Download the next APK from this repository's [Releases](https://github.com/pesh29883/TapKit/releases) and choose **Update**. Android requires the same signing identity. See [Android signing and updates](https://developer.android.com/studio/publish/app-signing).

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Play Protect blocks installation | Keep protection enabled. Google can restrict downloaded apps that declare Accessibility. See [Google's explanation](https://developers.google.com/android/play-protect/warning-dev-guidance). Report the version and exact warning to the maintainer. |
| Accessibility is restricted after installation | Read [Android's restricted-settings guidance](https://support.google.com/android/answer/12623953?hl=en) and review the app and its permissions before deciding whether to grant access. |
| App conflicts with an existing package | Check the signing source and version. Return to the original install method. Uninstalling can erase saved positions and settings. |
| Phone is offline or unauthorized | Unlock the phone, reconnect a data cable, and check the debugging prompt on the phone. |
| Red button says Paused after release | Touch the red square to stop. Test again on the pad with Auto-pause off. |
| Pad works but another app ignores taps | Try a single manual touch after closing the overlay. Apps can handle simultaneous touches differently or ignore automated gestures. |
| Need to stop quickly | Touch the red square or turn the screen off. To revoke access, disable TapKit in Android Accessibility. |
