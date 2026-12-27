# Development and releases

## Build from source

1. Install Git, JDK 21 and the Android SDK. In Android Studio's SDK Manager, install Android SDK Platform 35, Build-Tools 35.0.0 and Platform-Tools.
2. Set `JAVA_HOME` to the JDK directory and `ANDROID_HOME` to the SDK directory. The usual Windows SDK location is `%LOCALAPPDATA%\Android\Sdk`.
3. Clone and build in PowerShell.

```powershell
git clone https://github.com/pesh29883/TapKit.git
Set-Location TapKit
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest assembleRelease
```

Use `./gradlew` on macOS or Linux. The wrapper pins Gradle 8.11.1. The app uses Kotlin 2.2.10, Android Gradle Plugin 8.9.2 and JVM 17 bytecode. Android Studio can open the project root directly.

- Development APK — `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned release — `app/build/outputs/apk/release/app-release-unsigned.apk`
- Host test reports — `app/build/reports/tests/testDebugUnitTest/index.html`
- Android lint — `app/build/reports/lint-results-debug.html`

On Windows, `Test-TapKit.cmd --build-only` compiles the debug app and runs the host tests without accessing a phone. Running the launcher without arguments asks before installing on one connected USB device.

## Optional on-device test

Use a dedicated Android test device with no conflicting installation. The test runner opens a detached practice pad, dispatches events only to that view and checks the Android gesture detector. It does not test cross-app input, device-specific touch exploration, or other apps. Instrumentation can interrupt a running TapKit session.

After installing the debug app and building the test APK, run these commands from the project root with Platform-Tools on your PATH.

```powershell
adb -d install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w local.tapkit.test/local.tapkit.PadTestRunner
adb -d uninstall local.tapkit.test
```

Check for a passing status and instrumentation code -1. The last command removes the test runner only.

## Version control

- Create a short-lived branch for a change. Submit a pull request to `main`. Review the Android checks and the test report before merging.
- In [version.properties](../version.properties), increase the Android version code on every release and set the semantic version. Use a patch release for fixes, a minor release for compatible features and a major release for breaking changes.
- Update [CHANGELOG.md](../CHANGELOG.md). Build from a clean checkout and review permissions, test results and the release signing identity. The Actions workflow checks that a version tag matches the version file.
- After the build passes, create an annotated tag such as `git tag -a v1.2.0 -m "TapKit 1.2.0"` on the matching commit. Push it with `git push origin v1.2.0`. Keep published tags immutable.

## Sign and distribute

The public release and the PC development build use different signing certificates. The official public release certificate SHA-256 fingerprint is

```text
96aaf993df9d3d9309b5cd58ede8f6f08e23071cb5f669667868b8ff174217a8
```

For maintainers on the original Windows signing machine, build the release and run `.\scripts\Sign-Release.ps1`. The script reads the private PKCS12 store and Windows user-protected password in `.signing`, signs the APK, verifies the signature and alignment, and produces an APK and SHA-256 checksum in `dist`. Upload only the versioned release APK and its checksum to the matching GitHub release. The workflow never receives a private signing key.

For an independent fork with a new signing identity, use `-InitializeKey` once. Use the same key for future updates. Never initialize a replacement key for an existing release. Keep a secure offline backup of both the keystore and its recoverable password in a password manager. Windows DPAPI password files depend on the Windows profile and machine. A copy of the Git repository alone cannot restore signing access.
