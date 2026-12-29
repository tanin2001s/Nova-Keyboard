# Nova Keyboard

A personal Android system keyboard (IME) built with Kotlin and Android's native InputMethodService.

## Direct APK download

The latest successful main-branch workflow publishes a direct APK asset at:

https://github.com/tanin2001s/Nova-Keyboard/releases/latest/download/Nova-Keyboard.apk

GitHub Actions artifacts are ZIP files. Use the GitHub Release asset above when you need the APK itself.

## Included in version 1.7

- Native Android InputMethodService keyboard.
- English QWERTY, offline Avro phonetic Bangla and UniJoy Unicode.
- Swipe left/right on the spacebar to switch English, Avro and UniJoy; no separate globe key.
- Compact layout with adjustable height and an optional 1–0 number row.
- Two-page punctuation and special-symbol keyboard, plus long-press symbol hints on letters.
- Faster Avro candidate strip with an offline lexicon and typo-tolerant matching.
- English live spelling suggestions and automatic fixes for common typos.
- Gboard-style press-and-hold backspace deletes whole words, accelerating while held; swipe-left also deletes words.
- Avro parser pre-warms in the background to reduce first-keystroke lag.
- Gboard-inspired key spacing, raised 3D keys, toolbar shortcuts, inline digit hints, and optional external AI Ask / translation actions.
- Clipboard history (up to 10 text items), emoji picker and voice typing through the device speech provider.
- Five local themes and settings for height, number row, symbol hints, spelling correction and haptics.
- Offline Quick Fix tool for a small set of spelling and basic grammar rules.
- Typed text is not sent to an AI server by this app.

## Known limitations

- The Avro lexicon is a starter dictionary, not the full official Avro dictionary or a complete predictive language model.
- English spelling suggestions and Quick Fix are rule-based, not generative AI and not equivalent to Gboard's full prediction/proofreading.
- Full generative AI rewriting requires an external AI provider, credentials and a privacy review; it is not silently enabled in this offline build.
- Voice typing depends on a compatible speech-recognition provider and may use that provider's network services.
- Clipboard history is local and Android may restrict clipboard access while the keyboard is not active.
- Five theme presets are included; arbitrary image/color editing and toolbar reordering are not included.
- The APK is debug-signed for personal use. Build/signature checks run in GitHub Actions; physical-device testing is still required.
## Install and enable

1. Download Nova-Keyboard.apk from the direct Release link.
2. Open the downloaded APK and approve Android's "Install unknown apps" prompt for the app used to download it, if Android asks.
3. Open Nova Keyboard.
4. Tap Enable Nova Keyboard, enable it in Android settings, then return.
5. Tap Choose Nova Keyboard and select Nova Keyboard.

The APK is a debug-signed personal-use build; it is not distributed through Google Play.
