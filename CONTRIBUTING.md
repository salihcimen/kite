# Contributing

Thanks for your interest. Bug reports, fixes and small improvements are all welcome.

## Before you start

For anything bigger than a small fix, please open an issue first so we can agree on the approach.

Some things are left out on purpose and won't be merged:

- revealing other players' names in ranked champ select,
- automatic tracking of enemy summoner spells or anything else that reads the game for you,
- anything that reads game memory or touches the game process.

These go against Riot's developer policies, and Kite only does what you could do yourself in the client.

## Setup

```sh
npm run setup          # bridge and desktop dependencies
npm test               # bridge tests
npm run desktop:mock   # desktop app with a simulated League client
```

The simulated client (`packages/bridge/src/mock.js`) goes through lobby, queue, ready check, champ select and a game, so you can work without running League. Please test against it, and never in a real ranked or normal game.

Android: open `apps/mobile` in Android Studio, or run `./gradlew assembleDebug`. See [apps/mobile/README.md](apps/mobile/README.md).

## Pull requests

- Keep each PR to one change.
- Run `npm test` and, if you touched the Android app, `./gradlew compileDebugKotlin`.
- If you add a client endpoint the phone calls, add it to `packages/bridge/src/lcu-allow.js` and its test.
- Write code comments in English. The UI has Turkish and English text; add both when you add UI text to the phone app.
- Screenshots help for UI changes.

## Project layout

See the table in the [README](README.md#development).
