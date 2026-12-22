<p align="center">
  <img src="docs/images/icon.png" width="96" alt="Kite">
</p>

<h1 align="center">Kite</h1>

<p align="center">Control the League of Legends client from your phone: accept matches, ban, pick, set runes and spells.</p>

<p align="center">
  <a href="https://github.com/salihcimen/kite/actions/workflows/ci.yml"><img src="https://github.com/salihcimen/kite/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/desktop-Windows-informational" alt="Windows">
  <img src="https://img.shields.io/badge/phone-Android%208%2B-informational" alt="Android 8+">
  <a href="https://github.com/salihcimen/kite/releases"><img src="https://img.shields.io/github/v/release/salihcimen/kite" alt="Latest release"></a>
</p>

<p align="center"><a href="README.tr.md">Türkçe</a></p>

![Kite desktop app](docs/images/desktop.png)

Kite has two parts: a small Windows app that runs next to the League client, and an Android app. The phone works on the same Wi-Fi or, through an encrypted relay, from anywhere.

## Features

- **Match found:** accept or decline from the phone, including from the lock screen notification.
- **Champ select:** hover, ban, pick and lock in; role, pick order and champion swaps; runes and summoner spells.
- **Automation** (runs on the PC, works with the phone off):
  - auto accept
  - auto ban from a list, one list for all roles or one per role
  - auto pick for your assigned role, with a short delay you can cancel from the phone
  - runes: the client's recommended page, or a page you build per champion
  - summoner spells: recommended, or your own pair per role and for ARAM (Smite stays in the jungle pair)
- **Lobby:** create a lobby, set role preferences, start and cancel the queue, custom games with bots.
- **Chat:** lobby, champ select and post-game group chat. Private messages are not shown.
- **In game:** scoreboard (KDA, CS, items), dragon and baron timers, tap-to-start timers for enemy summoner spells, reconnect.
- **After the game:** result, KDA and LP change, plus a daily summary on the desktop.

## How it works

The League client only accepts connections from the same computer (`127.0.0.1`). The desktop app is the bridge between that local API and your phone.

```mermaid
flowchart LR
  phone["Phone<br/>(Kite)"]
  subgraph pc["Your PC"]
    desktop["Kite desktop app"]
    client["League client<br/>(local API)"]
    desktop -- "127.0.0.1" --> client
  end
  phone -- "same Wi-Fi<br/>encrypted" --> desktop
  phone -. "other networks<br/>encrypted relay" .-> relay["Relay<br/>(Cloudflare Worker)"]
  relay -.-> desktop
```

- **Pairing:** scan the QR code on the desktop with the phone. The QR code holds a random 256-bit key; every message after that is encrypted with it (AES-256-GCM), on the local network and through the relay.
- **Relay:** forwards encrypted messages when the phone and the PC are on different networks. It can't read them and stores nothing. It's optional, and you can [host your own](services/relay).
- **Images:** champion and item images load from [CommunityDragon](https://communitydragon.org).

## Getting started

1. **PC:** download `Kite-Setup-x.y.z.exe` from [Releases](https://github.com/salihcimen/kite/releases) and install it. It lives in the system tray. If Windows Firewall asks, allow private networks. The installer isn't code-signed, so SmartScreen may show "Windows protected your PC": choose **More info → Run anyway**.
2. **Phone:** install `Kite-x.y.z.apk` from the same page (you'll need to allow installs from unknown sources).
3. **Pair:** tap **Scan QR code** on the phone and scan the code shown on the desktop. Allow notifications to get match found alerts.

Windows 10/11 and Android 8.0 or newer are required. Both apps are in English and Turkish. Something not working? See [troubleshooting](docs/troubleshooting.md).

## Safety and privacy

- Kite only uses the client's local API (LCU) and Riot's read-only [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api) during games. It doesn't read game memory, inject anything or touch the game process.
- The phone can only reach the client endpoints Kite needs ([list](packages/bridge/src/lcu-allow.js)). Store, loot and account settings are blocked even if someone gets hold of your pairing.
- **Is it safe for my account?** Nobody can promise that. Kite isn't registered with or approved by Riot, and Riot says the League Client API is "not officially supported for use with third party applications". Tools built on it are common, but Riot can change its rules or the API at any time. Use Kite at your own risk.
- **How it lines up with [Riot's developer policies](https://developer.riotgames.com/policies/general):** Kite only uses the local client API and the official read-only [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api), never touches the game process, and shows nothing the client doesn't already show you (no hidden players, no MMR). The policies don't mention auto accept, auto ban or auto pick, but they do say products "should not remove game decisions". That's why the automation is off by default, acts only on lists you set up yourself, and gives you a few seconds to cancel. Riot's League policy also names enemy cooldown tracking as an example of an unfair edge; the enemy summoner spell timers in Kite are manual (you tap when you see a spell used), but if you want to stay well clear of that line, don't use them.
- Kite connects to: your League client, CommunityDragon (images), Meraki Analytics (which roles each champion is played in, for the champion picker) GitHub (the desktop app checks once per start whether a newer release exists) and, if you leave it on, the relay. It doesn't send your account data anywhere.

More detail on the encryption and what the relay sees is in [SECURITY.md](SECURITY.md).

## FAQ

**Does it work with Vanguard?** Yes. Kite talks to the client's local API and never interacts with the game process.

**Do the phone and PC need to be on the same Wi-Fi?** No. On the same network they talk directly; elsewhere they use the relay. The phone switches between the two by itself.

**What if the relay is down or blocked?** The local connection keeps working. Some internet providers block `workers.dev` addresses; in that case either use the same Wi-Fi or [host the relay](services/relay) on your own domain.

**What happens when the PC sleeps?** The desktop app sleeps with it and the phone shows the PC as offline. Kite can't wake the PC.

**What happens when the phone sleeps?** Kite keeps a background connection with a notification, so match found alerts still arrive.

**Can I connect without the QR code?** Yes, with the 6-digit code shown on the desktop ("Connect with a code"). This only works on the same network and isn't encrypted, so prefer the QR code.

**iPhone?** Not at the moment.

## Development

You need Node.js 20+, and for the Android app JDK 17 and the Android SDK.

```sh
npm run setup          # install dependencies
npm test               # bridge tests
npm run lint           # ESLint
npm run desktop:mock   # desktop app with a simulated League client
```

The simulated client lets you go through lobby, queue, ready check, champ select and a game without running League.

| Folder | |
|---|---|
| [`apps/desktop`](apps/desktop) | Windows app (Electron) |
| [`apps/mobile`](apps/mobile) | Android app (Kotlin, Jetpack Compose) |
| [`packages/bridge`](packages/bridge) | Talks to the League client, serves the phone |
| [`services/relay`](services/relay) | Optional relay (Cloudflare Worker) |
| [`docs`](docs) | Architecture, protocol, LCU endpoints, development guide |

Contributions are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[MIT](LICENSE)

Kite isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or registered trademarks of Riot Games, Inc.
