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

Mint states that its model library assets are dedicated to the public domain under CC0 1.0 Universal, including model textures, with no attribution requirement. The workflow validates the GLB binary header and falls back to built-in meshes if an individual download is unavailable.

## Audio
No third-party sound recording is bundled in this build yet. Recorded and licensed weapon, aircraft, radar and impact audio remains a required final-release task.
