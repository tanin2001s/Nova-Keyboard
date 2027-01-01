# Asset licences and credits

## Three.js runtime
- Three.js r160 core and GLTFLoader are bundled at build time from jsDelivr's npm distribution.
- Three.js is distributed under the MIT License: https://github.com/mrdoob/three.js/blob/dev/LICENSE

## 3D aircraft
The Android build workflow downloads these model files from Mint's free 3D model library:
- Modern Fighter Jet: https://mint.gg/free-3d-models/modern-fighter-jet
- Military Surveillance Drone: https://mint.gg/free-3d-models/military-surveillance-drone
- Attack Helicopter: https://mint.gg/free-3d-models/attack-helicopter
- Stealth Bomber Flying Wing: https://mint.gg/free-3d-models/stealth-bomber-flying-wing
- Aircraft Carrier: https://mint.gg/free-3d-models/aircraft-carrier
- Military Barracks Building: https://mint.gg/free-3d-models/military-barracks-building
- Army Base: https://mint.gg/free-3d-models/collection/military-bases-and-bunkers

Mint states that its model library assets are dedicated to the public domain under CC0 1.0 Universal, including model textures, with no attribution requirement. The workflow validates each GLB binary header and the game uses built-in fallback meshes if an individual model download is unavailable.

## Recorded sound effects (CC0)
The workflow extracts audio preview URLs from SoundSpool pages for these Freesound CC0 recordings, then encodes local MP3 copies for offline playback:
- "MiniGun Shooting (Awesome Sound)" by Steelskull — CC0 / Public Domain: https://soundspool.com/sounds/minigun-shooting-awesome-sound
- "Explosion / Gun" by SamsterBirdies — CC0 / Public Domain: https://soundspool.com/sounds/explosion-gun
- "air show flyby 2007-08-18" by xyzr_kx — CC0 / Public Domain: https://soundspool.com/sounds/air-show-flyby-2007-08-18
- "Far Away Rocket Launch" by qubodup — CC0 / Public Domain: https://soundspool.com/sounds/far-away-rocket-launch

The game uses the minigun recording for firing, the explosion recording for destroyed targets, and the aircraft flyby recording for air traffic, and the rocket-launch recording for Iron Dome launches. Source pages identify the sounds as CC0; no attribution is required, but the source links are retained here.

## Scope note
The weapon/turret models are procedural game models, not manufacturer-grade replicas. Audio and visual balance still need device QA.
