<p align="center">
  <img src="docs/images/icon.png" width="88" alt="">
</p>

<h1 align="center">Kite</h1>

<p align="center">
  Control the League of Legends client from your phone.<br>
  Accept matches, ban and pick, and set up runes from anywhere, or let the PC do it while you're away.
</p>

<p align="center">
  <a href="https://github.com/salihcimen/kite/releases/latest"><img src="https://img.shields.io/github/v/release/salihcimen/kite?label=download" alt="Latest release"></a>
  <a href="https://github.com/salihcimen/kite/actions/workflows/ci.yml"><img src="https://github.com/salihcimen/kite/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <img src="https://img.shields.io/badge/Windows-10%20%7C%2011-0078D6" alt="Windows 10 and 11">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0 or newer">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
</p>

<p align="center">
  <a href="#getting-started">Getting started</a> ·
  <a href="#features">Features</a> ·
  <a href="#is-it-safe-to-use">Is it safe?</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="docs">Docs</a> ·
  <a href="README.tr.md">Türkçe</a>
</p>

<table align="center">
  <tr>
    <td align="center"><img src="docs/images/en/match-found.webp" width="140" alt="Match found screen with Accept and Decline buttons"><br><sub>Match found</sub></td>
    <td align="center"><img src="docs/images/en/champ-select.webp" width="140" alt="Champ select with an auto lock countdown that can be cancelled"><br><sub>Auto lock</sub></td>
    <td align="center"><img src="docs/images/en/in-game.webp" width="140" alt="In-game scoreboard with dragon and baron timers"><br><sub>In game</sub></td>
    <td align="center"><img src="docs/images/en/victory.webp" width="140" alt="Post-game screen with the result and LP change"><br><sub>After the game</sub></td>
    <td align="center"><img src="docs/images/en/automation.webp" width="140" alt="Automation settings on the phone"><br><sub>Automation</sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/en/desktop.webp" width="820" alt="Kite desktop app with auto accept, auto ban, auto pick, runes and summoner spells">
</p>

Kite has two parts: a small Windows app that runs next to the League client, and an Android app. On the same Wi-Fi the phone talks to the PC directly; anywhere else it goes through an encrypted relay. Both apps are free, open source and available in English and Turkish.

## Getting started

1. **On your PC**, download and run [**Kite-Setup.exe**](https://github.com/salihcimen/kite/releases/latest/download/Kite-Setup.exe). Kite starts in the system tray. If Windows Firewall asks, allow private networks.
   > The installer isn't code-signed yet, so Windows SmartScreen may say "Windows protected your PC". Choose **More info → Run anyway**. Each release lists SHA-256 checksums if you want to verify the file.
2. **On your phone**, download and install [**Kite.apk**](https://github.com/salihcimen/kite/releases/latest/download/Kite.apk). Android will ask you to allow installs from your browser or file manager.
3. **Pair them:** tap **Scan QR code** in the phone app and scan the code in the desktop app. Allow notifications so match found alerts can reach you.

That's it. The phone remembers the PC and reconnects by itself, at home or on mobile data.

| | Requirement |
|---|---|
| PC | Windows 10 or 11 (64-bit), with the League of Legends client |
| Phone | Android 8.0 or newer |
| Network | Same Wi-Fi, or internet on both sides for the relay |

**Updating:** the desktop app tells you when a new version is out. On the phone, install the new APK over the old one; your pairing and settings stay.

## Features

**On your phone**

- **Match found:** a full-screen alert with Accept and Decline, also from the lock screen.
- **Champ select:** hover, ban, pick and lock in; trade roles, pick order and champions; change runes and summoner spells.
- **Lobby:** choose a queue, set your roles, start or cancel matchmaking, play custom games with bots.
- **Chat:** lobby, champ select and post-game group chat. Private messages are never shown.
- **In game:** live scoreboard with items, dragon and baron timers, and enemy summoner spell timers you start with a tap. If you drop out of a game, reconnect from the phone.
- **After the game:** result, KDA and LP change, plus your record for the day.
- **Profile:** rank, recent games and match details.
- **Launch League** from the phone when the client is closed.

**On your PC** (runs even when your phone is off)

- **Auto accept** for every match found.
- **Auto ban** from your list, one list for all roles or one per role. Champions a teammate wants to play are skipped.
- **Auto pick** for your assigned role, after a short delay so you can cancel it from the phone or pick yourself.
- **Runes:** the client's recommended page, or your own page per champion. Your other pages are left alone.
- **Summoner spells:** recommended, or your own pair for each role and for ARAM.
- **Daily summary** of wins, losses and LP.

Every automation is off until you turn it on.

## How it works

The League client accepts connections only from the same computer. The desktop app connects to it on `127.0.0.1` and acts as the bridge to your phone.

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

- **Pairing:** the QR code carries a random 256-bit key. From then on every message is encrypted with AES-256-GCM, on the local network and through the relay.
- **Relay:** passes encrypted messages between the phone and the PC when they're on different networks. It can't read them and stores nothing. You can turn it off or [run your own](services/relay).
- **Limited access:** the phone can only reach the client features Kite needs ([list](docs/lcu-endpoints.md)). The store, loot, friends and account settings are blocked, even for a paired phone.

The [docs](docs) cover the [architecture](docs/architecture.md) and the [protocol](docs/protocol.md) in more detail.

## Is it safe to use?

**For your account:** nobody can promise that. Kite isn't endorsed by or registered with Riot Games, and Riot describes the client's local API as not officially supported for third-party apps. Tools built on that API are common, but Riot can change its rules or the API at any time. Use Kite at your own risk.

What Kite does to stay on the right side of [Riot's developer policies](https://developer.riotgames.com/policies/general):

- It uses only the client's local API and Riot's official, read-only [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api). It never reads game memory, injects code or touches the game process.
- It shows nothing the client doesn't already show you: no hidden players, no MMR, no enemy cooldowns read from the game.
- The policies say products "should not remove game decisions". That's why every automation is off by default, works from lists you set up, and auto pick waits a few seconds so you can cancel or choose yourself.
- Riot's policies name tracking enemy cooldowns as an unfair edge. Kite's enemy summoner spell timers only start when you tap them; if you want to stay well clear, simply don't use them.

**For your PC and data:** Kite installs for your user only and doesn't need admin rights. It talks to your League client, [CommunityDragon](https://communitydragon.org) for images, Meraki Analytics for champion role data, GitHub once per start to check for updates, and, if you leave it on, the relay. It has no accounts, ads or analytics; what it reads from the client only goes to your own phone. See [SECURITY.md](SECURITY.md) for details and for reporting a vulnerability.

## FAQ

**Does it work with Vanguard?**
Yes. Kite only talks to the client's local API and never interacts with the game process.

**Do the phone and PC need to be on the same Wi-Fi?**
No. On the same network they connect directly; elsewhere they use the relay. The phone switches between the two on its own.

**The phone can't connect over mobile data.**
Some internet providers block `workers.dev` addresses, which the default relay uses. Try another network to check. If that's the cause, use the same Wi-Fi or [host the relay](services/relay) on your own domain. More fixes are in [troubleshooting](docs/troubleshooting.md).

**Will match found alerts arrive when the phone is locked?**
Yes. Kite keeps a background connection with a small notification. If alerts arrive late, turn off battery optimization for Kite.

**What happens when the PC goes to sleep?**
The desktop app sleeps with it and the phone shows the PC as offline. Kite can't wake the PC.

**Can I connect without the QR code?**
Yes. Tap **Connect with a code** on the phone and enter the 6-digit code from the desktop app. This only works on the same network and isn't encrypted, so the QR code is the better choice. You can turn code connections off in the desktop settings.

**iPhone or Mac?**
Not yet. Both are on the [roadmap](docs/roadmap.md), and help is welcome.

**Does it cost anything?**
No. Kite is free and MIT licensed.

## Development

You'll need Node.js 20 or newer, and for the Android app JDK 17 and the Android SDK. You don't need League of Legends: the desktop app has a simulated client that goes through lobby, queue, champ select and a whole game.

```sh
npm run setup          # install dependencies
npm run desktop:mock   # desktop app with the simulated client
npm test               # bridge tests
npm run lint           # ESLint
```

| Folder | Contents |
|---|---|
| [`apps/desktop`](apps/desktop) | Windows app (Electron) |
| [`apps/mobile`](apps/mobile) | Android app (Kotlin, Jetpack Compose) |
| [`packages/bridge`](packages/bridge) | Connects to the League client and serves the phone; can also run without the desktop app |
| [`services/relay`](services/relay) | Optional relay (Cloudflare Worker) |
| [`docs`](docs) | Architecture, protocol, client endpoints, development guide, troubleshooting |

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first, and use [Discussions](https://github.com/salihcimen/kite/discussions) for questions and ideas or [Issues](https://github.com/salihcimen/kite/issues) for bugs.

## License

[MIT](LICENSE). See [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

Kite isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or registered trademarks of Riot Games, Inc.
