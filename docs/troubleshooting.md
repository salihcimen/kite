# Troubleshooting

**The desktop app says it's waiting for the client.** Open League of Legends and sign in; Kite connects within a few seconds. If League is installed somewhere unusual, add the path of its `lockfile` to `lockfiles` in `%APPDATA%\Kite\config.json`.

**The phone can't find the computer.**
- Same Wi-Fi: check that Windows Firewall allows Kite on private networks (Windows asks on the first start). Guest networks and some routers block devices from seeing each other; the internet connection still works then.
- Different networks: **Settings → Connection → Allow connections from other networks** must be on, and the PC must be online.

**"Connecting" never ends over the internet.** Some internet providers block `*.workers.dev`. Try the phone on mobile data to check. If that's the cause, use the same Wi-Fi or [host your own relay](../services/relay) on another domain.

**The phone was paired before but now can't connect.** Pairing was reset on the PC, or the app was reinstalled. Scan the QR code again.

**Windows shows "Windows protected your PC".** The installer isn't code-signed, so SmartScreen warns about it. Choose **More info → Run anyway**. You can check the download against the SHA-256 checksums in the release notes.

**Android blocks the install.** Allow installing unknown apps for the browser or file manager you used. Kite isn't on Google Play.

**Match found notifications are late or missing.** Allow notifications for Kite and turn off battery optimization for it (Settings → Apps → Kite → Battery → Unrestricted). Some phone makers stop background apps aggressively; see [dontkillmyapp.com](https://dontkillmyapp.com).

**Auto pick or auto ban did nothing.** It picks from the champions in your list that are still available, and only acts when it's your turn. If you pick by hand during the short delay, it stays out of the way.

**Rune page limit.** Kite writes to a page named `Kite: <champion>`. If all your pages are taken, rename one to start with `Kite: ` and Kite will reuse it.

**Logs.** **Settings → About → Open logs** in the desktop app (`%APPDATA%\Kite\logs\kite.log`). Attach it to a bug report after checking it for anything you don't want to share.
