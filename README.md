# GLOBAL AIR DEFENSE

Android landscape air-defence simulation prototype, isolated on the `global-air-defense` branch. The Nova Keyboard `main` branch is not changed.

## Current prototype features
- Touch aiming: horizontal drag traverses the turret; vertical drag changes elevation.
- Five selectable weapon profiles: C-RAM Centurion, Phalanx CIWS, Type 1130, Pantsir-S1 and Iron Dome.
- Five selectable scene profiles: battlefield, night base, open sea, mountain and desert.
- Mission waves and free simulation modes, moving hostile aircraft/drone targets, auto-tracking, manual firing, ammunition and hit/kill scoring.
- Android landscape build; local/offline gameplay loop.

## Important status
This is still an early native OpenGL ES prototype. It is **not yet the requested realistic final game**: detailed licensed CIWS 3D models, physically based materials, recorded/licensed weapon and environment audio, polished target/impact effects, settings/save/shop systems, device performance testing and final QA remain outstanding. Do not treat a prototype APK as the final release.

## Build
GitHub Actions builds and verifies a debug-signed personal-install APK.