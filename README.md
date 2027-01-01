# GLOBAL AIR DEFENSE

Landscape Android air-defence simulation project, isolated on the `global-air-defense` branch. The Nova Keyboard `main` branch is not changed.

## Current game implementation
- Offline Three.js WebGL renderer hosted in Android WebView through WebViewAssetLoader.
- Close turret camera, procedural detailed CIWS-style gun/mount, weapon profiles for C-RAM Centurion, Phalanx CIWS, Type 1130, Pantsir-S1 and Iron Dome.
- Build-time bundled GLTF aircraft models (fighter, drone, helicopter, bomber) with built-in fallback meshes.
- Five environments: battlefield, night base, open sea, mountain and desert.
- Mission waves and free simulation, moving hostile targets, manual traverse/elevation, auto tracking, firing, ammunition, hits/kills, tracers and explosion effects.
- Recorded Pixabay sound effects packaged for offline playback.
- Landscape Android APK; no runtime network connection required for game assets.

## Release quality status
This is a substantial playable prototype, but **not yet the requested final game**. Weapon systems are represented by procedural game models rather than detailed, accurate manufacturer models. The gameplay and audio need on-device QA, and remaining features such as persistent progression, shop/upgrades, save settings, target variety, better effects and performance tuning need completion. Do not label a build as final until those checks pass.

## Build
GitHub Actions downloads the 3D runtime, CC0 aircraft assets and licensed audio, builds the APK, verifies its package/signature and publishes a direct APK release. See `ASSET-LICENSES.md`.
