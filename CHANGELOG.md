# Changelog

All notable changes are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed
- Phone app built with Kotlin 2.4.20, Android Gradle Plugin 9.5 and Gradle 9.9; compiled against Android API 37.1 (target stays 36).
- Updated okhttp 5.5, Compose BOM 2026.12, core-ktx 1.20, kotlinx-serialization 1.13, kotlinx-coroutines 1.11, Coil 3.7, and ws 8.23.4 in the bridge.

## [1.1.0] - 2026-12-23

### Added
- Encrypted connection on the local network for QR-paired phones; no PIN is sent.
- Replay protection for requests over the relay and the local encrypted connection.
- Allowlist of client endpoints the phone may call; store, loot and account settings are blocked.
- Per-champion rune pages, per-role summoner spells (and ARAM), per-role ban lists.
- Role filters and League client favorites in champion pickers.
- English desktop app, installer and tray menu (follows the Windows language, can be changed in Settings).
- Desktop settings for the relay address, "connect with a code" and local network discovery.
- Desktop update check (shows a link when a newer release is on GitHub).
- Automation notices on the phone in its own language.
- The simulated client (`--mock`) is in English.

### Changed
- Renamed from Rift Remote to Kite. Desktop settings and pairing carry over; phones need to pair again.
- New default relay address: `kite-relay.kiteapp.workers.dev`.
- League install folder is read from Riot's install metadata instead of fixed paths.
- Unreadable config files are backed up instead of being silently reset.
- New logo and icons.
- Smaller Android app (about 2.5 MB, was 21 MB).
- The bridge only starts PowerShell to look for League every 30 seconds while League is closed.
- Desktop app updated to Electron 45.

### Removed
- Auto accept delay setting.

### Fixed
- After a game, the phone could briefly show the previous game's result while the new one was loading.
- Map names now follow the app language.
- Status bar icons were dark on phones using a light system theme.
- Automation settings on the phone describe your own rune pages and summoner spells when those are selected.

## [1.0.0] - 2026-12-21

First version, released privately as Rift Remote.
