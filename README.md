# FindMyPhone (Master + Client), Kotlin, no internet

Two Android apps, no INTERNET permission, no cloud:

* `master/` places a normal cellular call to your other phone (button RING MY PHONE, STOP, SIM selection, status).
* `client/` runs on the phone you want to find. It detects the incoming call, checks the caller against the
  number you saved, and plays a loud alarm over Silent mode.

See `docs/FEASIBILITY.md` for the architecture, API choices and limits, and `docs/TESTING_CHECKLIST.md`.

## Build
Requirements: Android Studio Meerkat (2024.3.2) or newer, JDK 17, Android SDK 36.
1. Open this folder in Android Studio and let Gradle sync. It downloads Gradle 8.11.1 from
   `gradle-wrapper.properties`; the wrapper jar/scripts are not included, so if you want `./gradlew`, run
   `gradle wrapper --gradle-version 8.11.1` once.
2. Pick the `master` run configuration for the Master phone and `client` for the Target phone (USB debugging on),
   or run `./gradlew :master:assembleDebug :client:assembleDebug` and install the APKs from
   `<module>/build/outputs/apk/debug/`.

## First-time setup on the Target phone
1. Open "Find My Phone (Client)". Do steps 1 to 6 (each opens a normal Android permission screen).
   If Android shows "restricted setting" for a sideloaded app: Settings > Apps > Find My Phone > menu > Allow restricted settings.
2. Enter the Master phone's number, choose the policy for hidden numbers, Save.
3. Press "Test alarm now", then STOP.

## Master phone
Open "Ring My Phone (Master)", allow Phone permissions, enter the Target number, pick the SIM, press RING MY PHONE.

## Notes
* Icons are system placeholders; replace them before distribution.
* Not compiled in the environment that produced it. If the first build reports an error, it will most likely be a
  version mismatch (AGP/Gradle/compileSdk); adjust `build.gradle.kts` to match your Android Studio.
