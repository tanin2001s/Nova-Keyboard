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

## Recorded sound effects
The build workflow downloads these recordings from Wikimedia Commons, extracts short MP3 clips with FFmpeg and packages them for offline playback:
- CIWS firing: "Phalanx Weapon System Conducts Pre-Action Calibration Firing Exercise at Al-Tanf Garrison", video by Staff Sgt. Fred Brown, U.S. Army, 26 February 2025. Public domain as U.S. Government work: https://commons.wikimedia.org/wiki/File:Phalanx_Weapon_System_Conducts_Pre-Action_Calibration_Firing_Exercise_at_Al-Tanf_Garrison_(954568).webm
- Explosion: "Explosions-LS100152.ogg", recorded by Fg2 at Nikko Toshogu Spring Festival, 18 May 2009. Public domain: https://commons.wikimedia.org/wiki/File:Explosions-LS100152.ogg
- Fighter flyby: "F-14A Tomcat supersonic flyby, 1986.ogv", U.S. Navy recording, circa 1986. Public domain: https://commons.wikimedia.org/wiki/File:F-14A_Tomcat_supersonic_flyby,_1986.ogv
- Rocket launch: "Apollo 8 liftoff.ogg", NASA recording. Public domain U.S. Government work: https://commons.wikimedia.org/wiki/File:Apollo_8_liftoff.ogg

The app bundles only the extracted audio clips, not the source videos. Source pages and credits are retained here.

## Scope note
The weapon/turret models are procedural game models, not manufacturer-grade replicas. Audio and visual balance still need device QA.
