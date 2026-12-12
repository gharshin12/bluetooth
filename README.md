# TV Bluetooth (Android TV)
Scan for nearby Bluetooth devices and pair them, D-pad friendly.

## Build the APK
1. Install Android Studio (or JDK 17 + Android SDK 34).
2. Open this folder in Android Studio and let Gradle sync.
3. Build > Build APK(s). Output: app/build/outputs/apk/debug/app-debug.apk
   (CLI: `gradle wrapper && ./gradlew assembleDebug`)

## Install on the TV
Enable Developer options > USB/Network debugging, then:
adb connect <tv-ip>:5555 && adb install app-debug.apk
