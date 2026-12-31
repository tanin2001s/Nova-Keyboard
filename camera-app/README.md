# Nova Camera

A personal Android camera with a custom purple camera launcher icon and one fixed photo preset:

**Clean up image and hard Bokeh effect**

## What it does

- Uses the phone's front and rear cameras.
- Captures a temporary image, detects the person locally with ML Kit Selfie Segmentation, and creates a strong blurred background.
- Adds on-device noise reduction, edge-detail restoration, tonal lift and restrained contrast/colour clean-up.
- Saves only the finished JPEG to **Pictures/Nova Camera**.
- Deletes the temporary camera capture after successful processing or failure.
- Does not upload photographs to a server and does not require an API key.

## Honest limitation

This is an on-device portrait-processing interpretation of the fixed prompt, not a generative image-editing service like ChatGPT or Gemini. It can separate people from the background and apply a strong bokeh-style blur, but it does not reconstruct details, remove arbitrary objects, or perform advanced AI retouching. The ML Kit selfie model may need an internet connection for its first download; photo processing itself is local.

## Build and verification

From this folder, use Gradle 8.9 with JDK 17:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The GitHub Actions build runs `testDebugUnitTest`, verifies the APK signature and package ID, and checks that the launcher icon is packaged.
