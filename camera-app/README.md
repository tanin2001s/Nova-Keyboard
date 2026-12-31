# Nova Camera v1.4

Nova Camera is an Android camera app with a fixed generative AI photo-editing prompt:

**Clean up image and hard Bokeh effect**

## Editable AI prompt

Open the gear icon in the camera header to edit the AI prompt. Save stores it on the phone using app-private preferences, so it remains after closing/reopening the app. Reset restores the universal default prompt. The app sends the saved prompt to the Worker with each photo; changing it changes only the model's edit instructions, not camera controls or Gallery saving. Prompts are limited to 1,000 characters.

## Real AI editing

The camera captures a temporary photo, prepares a model-compatible reference image (the current FLUX.2 Klein endpoint requires input images below 512×512), reads the saved prompt from camera settings, and sends it to the Nova Camera AI Worker. The Worker calls **FLUX.2 Klein 9B** through Cloudflare Workers AI using the exact prompt shown above. The returned AI-generated PNG is saved as a JPEG to **Pictures/Nova Camera**.

- Front and rear cameras, rear flash/torch where supported.
- Photo capture optimized for quality.
- Tap anywhere on the camera preview to trigger autofocus and auto-exposure at that point.
- Actual image-to-image AI editing; not just a local blur filter.
- Processing status shown while the model edits the photo.
- Only the final AI-edited image is saved to the Gallery.
- The original temporary capture is deleted after processing.
- No API key is embedded in the APK.

## AI demo

The same backend can be tested in a browser before installing the APK:

https://nova-camera-ai.current-affairs-bd-tanin.workers.dev/demo

Choose a photo and tap **Generate AI edit**. The page shows original and edited images side by side and lets you save the result.

## Free usage and limits

The Worker uses Cloudflare Workers AI. Cloudflare currently includes 10,000 Neurons per day at no charge; this resets at 00:00 UTC. Nova Camera adds its own limit of 20 requests globally per UTC day and 10 per network IP per day, leaving a buffer for other AI usage on the same Cloudflare account. Requests stop at the Nova Camera limit. They are not routed to a paid model or a paid fallback.

Cloudflare's account-level terms still apply: on a Free Workers plan, requests beyond the daily free allocation fail; on a Paid Workers plan, usage above that allocation can be billed. Nova Camera does not upgrade the plan or add a payment method.

## Photo privacy

The camera photo is uploaded to Cloudflare Workers AI for editing, so an internet connection is required. The Nova Camera Worker does not store the photo or edited result; it stores only daily usage counters. Cloudflare lists Zero Data Retention for the FLUX.2 Klein 9B model. The app saves only the edited result locally.

AI image editing is generative: it can occasionally alter fine details or facial features. Check the result before sharing it. It is not a direct connection to ChatGPT's image engine. OpenAI API image editing is a separate paid service and requires an API key.

## Build

From this folder, use Gradle 8.9 and JDK 17:

```bash
gradle testDebugUnitTest assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions runs the test/build task, checks the APK signature and package/version, and verifies that the Nova Camera launcher icon is packaged.


Nova Camera v1.4: FLUX.2 Klein 9B free-tier editing, exact default prompt, and tap-to-focus/auto-exposure on preview tap.
