# Monopoly Odisha for Android

Android and the [website](https://borough-club.jenaconstruction.workers.dev) load the same Monopoly Odisha game. The illustrated title screen, room setup, settings, music, lobby, and match UI all live in the [shared web source](https://github.com/raj45681/monopoly-odisha-web). A web deployment delivers game updates to both.

The Android app supplies the launch splash, system navigation, and clipboard and sharing controls. It imports the previous Android app's guest profile, room seats, theme, and music preference on upgrade. Each device keeps its own preferences and saved seats.

## Play

Open the app and choose **Start game**, then **Join room** or **Create room**. Share the six-digit room code or invitation link with players on either platform. Tables support 2–8 players and take at least two connected players to start.

Use **Settings** to choose white Light mode, charcoal Dark mode, or true-black AMOLED and toggle the soundtrack. Use **Return to title** from the game menu to pause your connection and **Resume last room** to return to your seat. The game connects to the live room service when it opens.

The voice preview adds **Voice** to the lobby and match. Choose **Join voice** to listen, then turn on the microphone when you want to talk. Android asks for microphone permission when you first turn it on. The speaker switch controls what you hear, and switching away from the app ends the call.

## Build

Use JDK 17 and install Android SDK Platform 36. The app supports Android 8.0 and up.

```powershell
.\gradlew.bat :app:assembleDebug
```

The installable debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
