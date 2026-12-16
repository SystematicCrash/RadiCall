# ChemiCall

Online meeting Android application written in Java using the Android Views framework.

## Tech Stack

- **Language:** Java (Java 17 target)
- **UI:** Android Views, XML layouts, ViewBinding, Material Components 3
- **Build System:** Gradle (AGP + Version Catalog)
- **SDK Targets:** `minSdk 24`, `targetSdk 36`, `compileSdk 36`

## Project Structure

- `app/src/main/java/com/chemicall/app/MainActivity.java` — Main entry activity
- `app/src/main/res/layout/activity_main.xml` — Main screen layout using Android Views
- `app/src/test/java/com/chemicall/app/` — Local JVM unit tests
- `app/src/androidTest/java/com/chemicall/app/` — Instrumented tests

## Building & Testing

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
