# Monopoly Odisha for Android

A private property board game set in Odisha. The Android app and the website sit at the same live tables. Either version can host a room for 2–8 players, and every seat uses the same rules, board, and room code.

## Play

1. Open Monopoly Odisha and tap **Start game**.
2. Pick **Create room** to choose your avatar and set the number of seats. Use **Join room** to enter a friend's 10-character code or paste their invitation link.
3. In the lobby, copy the invite and send it to your friends. Browser players can open the link on the [game website](https://borough-club.jenaconstruction.workers.dev). Android players can paste the same link into **Join room**.
4. Once at least two players are at the table, the host can start the match.

**Settings** offers Light and Dark themes and optional music. New installs start in Light mode with music off. During a match, open **Game menu** and choose **Game settings**. **Return to title** keeps your seat available through **Resume last room**. Use the room's **Leave table** action when you want to give up your seat.

## Build

Use JDK 17 and install Android SDK Platform 36. The app supports Android 8.0 and up.

```powershell
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It can be installed on an emulator or a device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Multiplayer

The title screen, room setup, avatar picker, settings, and invite sharing are native Android UI. Lobby and match screens use the shared [web game](https://github.com/raj45681/monopoly-odisha-web) in a WebView with the Android artwork and colors. The app connects to the same Cloudflare rooms as the browser, so dice, turns, money, chat, and game actions stay synchronized. The room credential is stored locally on the device. An invite contains only the room code.

## Artwork and music

The [tycoon mascot](app/src/main/res/drawable-nodpi/tycoon_mascot.webp) and [landmark doodles](app/src/main/res/drawable-nodpi/landmark_doodles.webp) were created with the built-in ImageGen tool, resized, and saved as transparent WebP files. The avatars come from the companion web game. *Evening Table* is an original synthesized 36-second loop bundled as Ogg Vorbis.

<details>
<summary>Tycoon mascot prompt</summary>

> Use case: illustration-story. Asset type: a standalone character sprite for the title screen of an original family property board game set in Odisha. Draw an expressive, instantly recognizable older Odia business tycoon with a big grin, broad eyebrows, swept-back black hair with silver temples, no facial hair and no hat. He wears a warm saffron-yellow Nehru vest with an ink-green pocket square over a rolled-sleeve cream kurta. With a broad, stage-magician gesture, he presents two chunky red dice tumbling above one open hand and carries a large mint title deed printed with a small house icon under his other arm. Three-quarter waist-up composition, the whole silhouette, head, arms, deed, and dice contained with comfortable room around the edges. Thick and thin near-black forest ink, hand-drawn 1930s cozy tabletop-box and newspaper cartoon energy, bold clean shapes, limited spot colors, very light ink hatching in the shadows and lively readable facial expression. Original character design with a compact, slightly exaggerated upper body and dynamic hands, polished game illustration. Use true transparent background outside the silhouette. Square composition. No lettering, logos, rectangle, border, pedestal, scenery, heavy grain, bow tie, tuxedo, top hat, or monocle.

</details>

<details>
<summary>Landmark doodles prompt</summary>

> Use case: illustration-story. Asset type: transparent hand-inked landmark backdrop for the portrait menu of an original Odisha property board game. Design a GENTLE, spacious collage of the real types of landmarks on the game board with six clearly separated vignette silhouettes in a loose oval across the page: the carved Konark Sun Temple chariot wheel, the small arched Mukteswar temple gateway and curving shikhara, a palm and beach waves at Puri, an Odisha passenger train at Sambalpur Junction, the rounded Dhauli peace-pagoda dome and stairs, and Duduma Falls tumbling over stepped rocks. Feature the biggest sketches along the left and right sides and leave the middle open for a game mascot overlay. Tie them together loosely with short hand-drawn dashed route lines and a few tiny diamond sparks. Keep generous negative space. A single dark forest-green ink color, line drawings only, hand-letterpress comic and board-game spot illustration style, varied ink weight, sparse hatching, open areas with transparent alpha through the scene. Clearly connected with classic tabletop property games while original. Tall portrait composition, true transparent background. No wash, no fill behind the drawings, no color blocks, no labels or words, no figures, no interface, no map boundary or boxes.

</details>
