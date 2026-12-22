# Mobile app (Android)

Kotlin + Jetpack Compose. Talks to the desktop app over the local network or the encrypted relay.

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # JVM unit tests (pairing link and frame format shared with the bridge)
./gradlew compileDebugKotlin   # quick compile check
```

Needs JDK 17 (Android Studio's bundled JBR works) and the Android SDK.

Release builds are shrunk with R8 ([`proguard-rules.pro`](app/proguard-rules.pro)). They read their signing key from environment variables or `keystore.properties` (see [`keystore.properties.example`](keystore.properties.example)). Without one they fall back to the debug key and must not be published.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Talk to the computer on the local network or through the relay |
| `CHANGE_WIFI_MULTICAST_STATE` | Hear the desktop app's discovery broadcast on Wi-Fi |
| `POST_NOTIFICATIONS`, `VIBRATE` | "Match found" and "your turn" alerts |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `WAKE_LOCK` | Keep the connection to the computer while the phone is in your pocket |
| `USE_FULL_SCREEN_INTENT` | Show the accept screen over the lock screen when a match is found (the ready check only lasts ~10 seconds). If the system doesn't grant it, a normal high-priority notification is shown instead. |

No camera permission: QR codes are read with Google's code scanner, which runs outside the app.
