# GLOBAL AIR DEFENSE

Landscape Android air-defence simulation project, isolated on the `global-air-defense` branch. The Nova Keyboard `main` branch is not changed.

## Current game implementation
- Offline Three.js WebGL renderer hosted in Android WebView through WebViewAssetLoader.
- Close turret camera, detailed procedural gun/mount, weapon profiles for C-RAM Centurion, Phalanx CIWS, Type 1130, Siren naval decoy (Outfit DLH-style soft-kill countermeasure) and Iron Dome.
- Build-time bundled GLTF aircraft models (fighter, drone, helicopter, bomber), plus realistic carrier, barracks and army-base scene models, with built-in fallback meshes.
- Five environments: battlefield, night base, open sea, mountain and desert.
- Mission waves and free simulation, moving hostile targets, manual traverse/elevation, auto tracking, firing, ammunition, hits/kills, tracers and explosion effects.
- Siren operates as a naval decoy countermeasure against incoming missile targets in the open-sea environment; it is not represented as a gun.
- Recorded CIWS firing, explosion, F-14 flyby, rocket launch, turret motor, radar alert and ambient wind audio packaged for offline playback under their source licences.
- Local upgrade shop with credits, ammunition, fire-control and rapid-feed upgrades; progress persists locally.
- Base integrity, mission restart, pause, wide camera and performance/high graphics selection.
- Landscape Android APK; no runtime network connection required for game assets.

## Release quality status
This is a substantial playable prototype, but **not yet the requested final game**. Weapon systems are represented by procedural game models rather than detailed, accurate manufacturer replicas. Gameplay balance, actual device compatibility/performance, visual polish and audio mix need on-device QA. Do not label a build as final until those checks pass.

## Build
GitHub Actions downloads the 3D runtime, CC0 aircraft assets and recorded CC0 audio, validates game JavaScript, builds the APK, verifies its package/signature and publishes a direct APK release. See `ASSET-LICENSES.md`.
