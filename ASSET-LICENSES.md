# Asset licences

## Three.js runtime
- Three.js r160 core and GLTFLoader are bundled at build time from jsDelivr's npm distribution.
- Three.js is distributed under the MIT License: https://github.com/mrdoob/three.js/blob/dev/LICENSE

## 3D aircraft
The Android build workflow downloads these model files from Mint's free 3D model library:
- Modern Fighter Jet: https://mint.gg/free-3d-models/modern-fighter-jet
- Military Surveillance Drone: https://mint.gg/free-3d-models/military-surveillance-drone
- Attack Helicopter: https://mint.gg/free-3d-models/attack-helicopter
- Stealth Bomber Flying Wing: https://mint.gg/free-3d-models/stealth-bomber-flying-wing

Mint states that its model library assets are dedicated to the public domain under CC0 1.0 Universal, including model textures, with no attribution requirement. The workflow validates each GLB binary header and the game uses built-in fallback meshes if an individual model download is unavailable.

## Recorded sound effects
The build workflow extracts the official media URLs from Pixabay's structured audio metadata and downloads:
- "Minigun" by Breviceps (Freesound), 5 seconds: https://pixabay.com/sound-effects/film-special-effects-minigun-95091/
- "Explosion Sound Effect" by DRAGON-STUDIO: https://pixabay.com/sound-effects/film-special-effects-explosion-sound-effect-425455/
- "Fighter Jet Overhead" by u_xg7ssi08yr: https://pixabay.com/sound-effects/film-special-effects-fighter-jet-overhead-355468/

These sound effects are marked free under the Pixabay Content License. They are packaged into the APK for offline playback; no runtime audio download is required. Source and licence records are retained here.

## Scope note
The weapon/turret models are currently procedural game models, not manufacturer-grade replicas. Final audio mix, detailed CIWS/C-RAM models, and device QA still need validation.
