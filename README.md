# Nova Keyboard

A personal Android system keyboard (IME) built with Kotlin and Android's native InputMethodService.

## Build and install
GitHub Actions builds a debug APK on every push to `main`. Download the `nova-keyboard-debug-apk` artifact from the latest successful run in the Actions tab. Install the APK on Android, open Nova Keyboard, enable it in system keyboard settings, then select it from the input-method picker.

## Included in version 1.2
- Native Android keyboard service usable in other apps
- English QWERTY input
- Offline Avro Phonetic conversion using the bundled MPL-1.1 licensed Avro parser
- UniJoy Unicode fixed-layout key map with Shift layer and hasanta/vowel handling
- Swipe the spacebar left/right or tap the language key to switch English, Avro and UniJoy
- Shift, number/symbol layout, backspace and enter
- Emoji quick panel
- Paste text from the Android system clipboard
- Three local keyboard color themes; selection is saved on-device
- No typed-key network upload; current typing and utility features run locally

## Not yet implemented
- Full Avro dictionary candidate bar, spelling suggestions and personal dictionary
- Voice typing / voice translation
- AI Ask, AI rewrite, grammar correction and live translation
- Clipboard history beyond Android's current clipboard item
- Custom toolbar reordering, custom theme editor, word prediction and Gboard-level autocorrect

This is a personal-use early IME build, not a feature-complete Gboard replacement. The debug APK is suitable for sideloading and personal testing.
