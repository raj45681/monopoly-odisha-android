# Monopoly Odisha for Android

A private property board game set in Odisha. The Android app and the website sit at the same live tables. Either version can host a room for 2–8 players, and every seat uses the same rules, board, and room code.

## Play

1. Open Monopoly Odisha and tap **Start game**.
2. Pick **Create room** to choose your avatar and set the number of seats. Use **Join room** to enter a friend's 10-character code or paste their invitation link.
3. In the lobby, copy the invite and send it to your friends. Browser players can open the link on the [game website](https://borough-club.jenaconstruction.workers.dev). Android players can paste the same link into **Join room**.
4. Once at least two players are at the table, the host can start the match.

**Settings** offers Light and Dark themes and optional music. The app starts in Dark mode with music off. During a match, open **Game menu** and choose **Game settings**. **Return to title** keeps your seat available through **Resume last room**. Use the room's **Leave table** action when you want to give up your seat.

## Build

Use JDK 17 and install Android SDK Platform 36. The app supports Android 8.0 and up.

```powershell
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It can be installed on an emulator or a device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Multiplayer

The title screen, room setup, avatar picker, settings, and invite sharing are native Android UI. Lobby and match screens use the shared [web game](https://github.com/raj45681/monopoly-odisha-web) in a WebView. The app connects to the same Cloudflare rooms as the browser, so dice, turns, money, chat, and game actions stay synchronized. The room credential is stored locally on the device. An invite contains only the room code.

## Artwork and music

The title scene is an original ImageGen illustration, resized and encoded to WebP. The avatars come from the companion web game. *Evening Table* is an original synthesized 36-second loop bundled as Ogg Vorbis.

<details>
<summary>Title-scene illustration prompt</summary>

> Use case: stylized-concept. Asset type: portrait title-screen backdrop for an original premium Android property board game set in Odisha, India. Illustrate a cinematic nightfall journey in layered hand-painted watercolor and gouache with controlled detail. A sculptural sandstone chariot wheel inspired by Konark Sun Temple stands near the water in the middle-upper center of the image, softly lit by warm amber lanterns. A low silhouette of Kalinga temple architecture and distant eastern hills, a reflective shoreline and palm fronds at the edges. Midnight indigo, petrol blue, muted teal, sparse turmeric gold and warm sandstone. Gentle depth and luminous reflections, clear distinct Odisha landmark rather than generic fantasy. Designed to crop slightly on tall phones; keep the central landmark comfortably inside the middle 60% of width. The lower 42% fades naturally into very dark ink-blue calm water, almost empty for overlaying an app title and large native buttons. Limit bright details near the upper system status bar. Highly finished premium board-game cover feeling, editorial, tranquil but adventurous. No lettering, numbers, game logo, watermark, frames, UI, playing pieces or modern signage. Tall portrait composition.

</details>
