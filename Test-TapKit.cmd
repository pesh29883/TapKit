@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
title TapKit - Android development test
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not exist "%ADB%" (
    echo Android SDK platform-tools not found. Check ANDROID_HOME.
    goto failed
)
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\lib\jvm.cfg" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined JAVA_HOME if exist "%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2\bin\java.exe" set "JAVA_HOME=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"
echo Building the local TapKit development app and running its unit tests...
call "%~dp0gradlew.bat" --console=plain :app:assembleDebug :app:testDebugUnitTest
if errorlevel 1 goto failed
if /i "%~1"=="--build-only" exit /b 0
echo.
echo Connect one unlocked Android phone by USB. Approve debugging only for your own PC.
"%ADB%" -d get-state
if errorlevel 1 (
    echo Check your data cable, USB debugging, and the authorization prompt on your phone.
    echo Disconnect any other USB Android devices and run this test again.
    goto failed
)
echo Connected Android model
"%ADB%" -d shell getprop ro.product.model
if errorlevel 1 goto failed
choice /c YN /n /m "Install or update the TapKit debug build on this USB device? [Y/N] "
if not "%errorlevel%"=="1" exit /b 0
"%ADB%" -d install -r "%~dp0app\build\outputs\apk\debug\app-debug.apk"
if errorlevel 1 (
    echo Installation failed. Keep Play Protect enabled. Save the error above for diagnosis.
    goto failed
)
echo Open TapKit on the phone and try the practice pad first.
echo Turn USB debugging off when you finish testing.
pause
exit /b 0

:failed
if /i not "%~1"=="--build-only" pause
exit /b 1
