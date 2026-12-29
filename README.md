# Nova Keyboard

A personal Android system keyboard (IME) built with Kotlin and Android's native InputMethodService.

## Direct APK download

The latest successful main-branch workflow publishes a direct APK asset at:

https://github.com/tanin2001s/Nova-Keyboard/releases/latest/download/Nova-Keyboard.apk

GitHub Actions artifacts are ZIP files. Use the GitHub Release asset above when you need the APK itself.

## Included in version 1.3

- Native Android keyboard service that can be enabled as the system keyboard
- English QWERTY input
- Offline Avro Phonetic conversion using the bundled MPL-1.1 licensed Avro parser
- Offline starter Bangla candidate lexicon displayed while typing in Avro mode
- UniJoy Unicode fixed-layout key map with Shift layer and hasanta/vowel handling
- Swipe the spacebar left/right or tap the language key to switch English, Avro and UniJoy
- Shift, number/symbol layout, backspace and enter
- Emoji quick panel
- On-device clipboard history (up to 10 text items) and clipboard paste
- Five local keyboard color themes; selection is saved on-device
- Optional voice typing through the Android device's installed speech-recognition provider
- Basic offline English typo corrections for common errors
- Typed text and clipboard history are not sent to a server by this app

## Known limitations

- The Avro candidate list is a small offline starter lexicon, not the full official Avro dictionary or a complete suggestion engine.
- English correction is a small fixed list, not Gboard-level autocorrect or predictive typing.
- Voice typing depends on a compatible speech-recognition app/service being installed and may use that provider's network services.
- No AI Ask, AI rewrite, grammar correction or live translation is included.
- Clipboard history is local and limited to text captured while Nova Keyboard's input service is running; Android may restrict clipboard access in the background.
- Custom theme editor and toolbar reordering are not included.

## Install and enable

1. Download Nova-Keyboard.apk from the direct Release link.
2. Open the downloaded APK and approve Android's "Install unknown apps" prompt for the app used to download it, if Android asks.
3. Open Nova Keyboard.
4. Tap Enable Nova Keyboard, enable it in Android settings, then return.
5. Tap Choose Nova Keyboard and select Nova Keyboard.

The APK is a debug-signed personal-use build; it is not distributed through Google Play.
