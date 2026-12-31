# Dual Audio Virtual Room

Native Kotlin Android app for the Infinix Hot 10S X689B / Android 11.

- Creates a logical room with two earbud slots.
- Lists paired Bluetooth devices and preselects HOCO/QCY by device name when available.
- Reads connected A2DP devices and Android audio outputs.
- Clearly separates Bluetooth connection state from media output state.

Important: an ordinary Android 11 app cannot create a second independent A2DP transport. The Virtual Room does not bypass Android's Bluetooth stack and does not claim simultaneous playback unless Android exposes it.

Build with Gradle 8.9 using: gradle assembleDebug
