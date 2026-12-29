# Nova Keyboard

A personal Android system keyboard (IME). Built with Kotlin and Android's native InputMethodService.

## Build and install
GitHub Actions builds a debug APK on every push to `main`. Download the `nova-keyboard-debug-apk` artifact from the latest successful run in the Actions tab. Install the APK on Android, open Nova Keyboard, enable it in system keyboard settings, then select it from the input-method picker.

## Working in this build
- Native Android keyboard service usable in other apps
- English QWERTY input
- Offline Avro Phonetic conversion using the bundled MPL-1.1 licensed Avro parser
- UniJoy Unicode fixed-layout key map, including Shift layer and hasanta/vowel handling
- Swipe the spacebar left/right or tap the language key to switch English, Avro and UniJoy
- Shift, number/symbol layout, backspace and enter
- No network access is required for the current keyboard input features

## Not yet implemented
- Full Avro dictionary candidate bar, spelling suggestions and personal dictionary
- Voice typing / voice translation
- AI Ask, AI rewrite, grammar correction and live translation
- Clipboard history, emoji panel, themes and toolbar customization
- Word prediction and Gboard-level autocorrect

This is a functioning early IME build, not a feature-complete Gboard replacement. The debug APK is suitable for sideloading and personal testing.
