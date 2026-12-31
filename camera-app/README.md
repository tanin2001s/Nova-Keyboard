# Nova Camera v1.5

Nova Camera is an Android camera with two selectable AI photo-editing providers.

## AI provider selection

Open Settings (gear icon) and choose an AI provider:

- **FLUX.2 Klein 9B (Built-in):** The existing Nova Camera hosted inference service. It is the stable default and has a 5-edit global daily cap and 5-edit per-network-IP cap. Images are resized to the endpoint's 511-pixel maximum.
- **Qwen Image Edit 2509 (Public GPU):** Uses the public community demo `prithivMLmods/Qwen-Image-Edit-2509-LoRAs-Fast`, based on Qwen Image Edit 2509 with a fast transformer/LoRA. Nova Camera sends an image and the saved prompt directly to its public queued Gradio `/gradio_api/call/edit_image` endpoint. No API key is embedded or required by the app. The request uses the Light-Restoration adapter and 8 inference steps.

Qwen is experimental. The public GPU is shared and can be queued, paused, rate-limited, or unavailable. Its free quota is controlled by the host, not Nova Camera. Processing may take longer than 30–60 seconds, and no unlimited free usage is promised. If Qwen is unavailable, select FLUX in Settings and retry. The app does not silently switch providers.

## Editable prompt

The gear icon opens AI Settings. The selected provider and prompt are saved privately on the phone. Reset restores the default prompt. The prompt is sent with each edit and does not alter camera controls or Gallery saving.

Default prompt: **Clean up image and hard Bokeh effect**

## Camera features

- Front and rear camera switching.
- Rear flash/torch where supported.
- Tap-to-focus and auto-exposure.
- Photo capture optimized for quality.
- Selectable AI provider and editable prompt.
- Processing status and readable error messages.
- Only the final AI-edited image is saved to **Pictures/Nova Camera**.
- Latest edited photo thumbnail persists after app restart.

## Privacy

Photos are uploaded to the selected external AI provider for processing. The Nova Camera app does not store uploaded source images on its own backend. Qwen requests go to a public third-party demo; do not upload confidential or sensitive images. AI editing can alter details, so review the result before sharing.

## Build

From this folder, use Gradle 8.9 and JDK 17:

```bash
gradle testDebugUnitTest assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
