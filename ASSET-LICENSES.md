# Asset licences and credits

## Three.js runtime
- Three.js r160 core and GLTFLoader are bundled at build time from jsDelivr's npm distribution.
- Three.js is distributed under the MIT License: https://github.com/mrdoob/three.js/blob/dev/LICENSE

## 3D models
The Android build workflow downloads these model files from Mint's free 3D model library:
- Modern Fighter Jet: https://mint.gg/free-3d-models/modern-fighter-jet
- Military Surveillance Drone: https://mint.gg/free-3d-models/military-surveillance-drone
- Attack Helicopter: https://mint.gg/free-3d-models/attack-helicopter
- Stealth Bomber Flying Wing: https://mint.gg/free-3d-models/stealth-bomber-flying-wing
- Aircraft Carrier: https://mint.gg/free-3d-models/aircraft-carrier
- Military Barracks Building: https://mint.gg/free-3d-models/military-barracks-building
- Army Base: https://mint.gg/free-3d-models/collection/military-bases-and-bunkers

Mint states that its model library assets are dedicated to the public domain under CC0 1.0 Universal, including model textures, with no attribution requirement. The workflow validates each GLB binary header and the game uses built-in fallback meshes if an individual model download is unavailable.

## Recorded sound effects (U.S. Government public-domain video audio)
The build workflow downloads the public-domain DVIDS MP4 sources, extracts short audio clips with FFmpeg, and packages only the MP3 audio into the APK:
- CIWS gunfire: "Phalanx Close-In Weapons System (CIWS)", video by PO1 Jesse Monford, Defense Media Activity – Navy Production, DVIDS video 462336: https://www.dvidshub.net/video/462336/phalanx-close-weapons-system-ciws
- Explosion / impact ambience: "Mortars Live-Fire Training", video by SSG James Avery, 1st Brigade Combat Team, 10th Mountain Division, DVIDS video 582456: https://www.dvidshub.net/video/582456/mortars-live-fire-training
- Jet flyby: "149th Fighter Wing Flyover in Lubbock, Texas", video by Texas Military Department, DVIDS video 752141: https://www.dvidshub.net/video/752141/149th-fighter-wing-flyover-lubbock-texas
- Missile launch: "USS Shoup Launches SM-2 Missile During Live Fire With a Purpose Exercise", video by Neil Mabini, Naval Surface Warfare Center, Corona Division, DVIDS video 857966: https://www.dvidshub.net/video/857966/uss-shoup-launches-sm-2-missile-during-live-fire-with-purpose-exercise

Each source page marks the work PUBLIC DOMAIN. DVIDS requests compliance with its copyright restrictions and appropriate media attribution; credits are retained here. The app uses the extracted audio only, not the source videos.

## Scope note
The weapon/turret models are procedural game models, not manufacturer-grade replicas. Audio and visual balance still need device QA.
