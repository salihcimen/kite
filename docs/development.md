# Development

You don't need League of Legends (or a Riot account) to work on Kite. The bridge has a **simulated client** (`packages/bridge/src/mock.js`) that plays through a whole game: lobby → queue → match found → champ select with bots → in game → post-game, with the same endpoints and event shapes as the real client.

## Setup

```sh
npm run setup        # installs root, bridge and desktop dependencies
npm test             # bridge tests
npm run lint         # ESLint
```

## Desktop app with the simulated client

```sh
npm run desktop:mock
```

The window shows "SIMULATION" in the profile corner. Everything works as with a real client, including pairing a phone.

Development-only environment variables (ignored by the installed app):

| Variable | Effect |
|---|---|
| `KITE_USERDATA` | Separate data folder, so a dev copy doesn't touch your installed Kite |
| `KITE_PORT` | Different bridge port, to run next to the installed app |
| `KITE_SHOTS`, `KITE_SHOTS_PAGES` | Save screenshots of each page into a folder (used for design comparisons) |
| `MOCK_TIME` | Stretch the simulated champ select timers, e.g. `MOCK_TIME=3` |

## Bridge without the desktop app

```sh
npm run bridge:mock  # simulated client, prints a QR code in the terminal
```

See [packages/bridge/README.md](../packages/bridge/README.md) for the headless mode.

## Phone app

Open `apps/mobile` in Android Studio, or build from the command line. Gradle needs to know where the Android SDK is: Android Studio writes it to `local.properties` the first time you open the project; otherwise set `ANDROID_HOME` (on Windows usually `%LOCALAPPDATA%\Android\Sdk`).

```sh
cd apps/mobile
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Install the debug APK on a phone or emulator on the same network as the PC running `npm run desktop:mock`, then scan the QR code. On an emulator, scanning is awkward; use **Connect with a code** with `10.0.2.2` (the emulator's address for your PC) and the 6-digit code from the desktop window.

## Relay

```sh
cd services/relay
npx wrangler dev
```

Point the desktop app at it in **Settings → Connection → Relay address** (for local testing a reachable host is needed; `wrangler dev --remote` or a deployed test worker is easiest).

## Before a pull request

- `npm test`, `npm run lint` and, if you touched the phone app, `./gradlew testDebugUnitTest`
- Try the change in the simulated client
- UI text in both languages: the phone uses `t("Türkçe", "English")`, the desktop adds the English text to `apps/desktop/renderer/i18n.js`
