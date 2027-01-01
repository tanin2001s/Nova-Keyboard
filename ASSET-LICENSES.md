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
- Military Utility 4x4: https://mint.gg/free-3d-models/military-utility-4x4
- Armored Personnel Carrier: https://mint.gg/free-3d-models/armored-personnel-carrier

Mint states that its model library assets are dedicated to the public domain under CC0 1.0 Universal, including model textures, with no attribution requirement. The workflow validates each GLB binary header and the game uses built-in fallback meshes if an individual model download is unavailable.

## Recorded sound effects
The build workflow downloads original recordings from Wikimedia Commons, trims/transcodes short MP3 clips with FFmpeg and packages them for offline playback:
- CIWS gunfire: "Phalanx Weapon System Conducts Pre-Action Calibration Firing Exercise at Al-Tanf Garrison", video by Staff Sgt. Fred Brown, U.S. Army, 26 February 2025. U.S. Government work, public domain: https://commons.wikimedia.org/wiki/File:Phalanx_Weapon_System_Conducts_Pre-Action_Calibration_Firing_Exercise_at_Al-Tanf_Garrison_(954568).webm
- Explosion: "Explosions-LS100152.ogg", recorded by Fg2 at Nikko Toshogu Spring Festival, 18 May 2009. Public domain: https://commons.wikimedia.org/wiki/File:Explosions-LS100152.ogg
- Fighter flyby: "WWS SaabJ35DDraken8211passingtwotimes.ogg", two recorded Saab J-35D Draken flybys; recorded by Rune Malmberg and provided by Work With Sounds / Torsten Nilsson with the Swedish Air Force Museum. CC BY 4.0: https://commons.wikimedia.org/wiki/File:WWS_SaabJ35DDraken8211passingtwotimes.ogg
- Rocket launch: "Apollo 8 liftoff.ogg", NASA recording. U.S. Government work, public domain: https://commons.wikimedia.org/wiki/File:Apollo_8_liftoff.ogg
- Turret motor movement: "Compressor motor.ogg", recorded by stephan and released into the public domain via PDSounds: https://commons.wikimedia.org/wiki/File:Compressor_motor.ogg
- Radar detection: "Search Radar Detection Sound.ogg", Japan Ministry of Defense, Government of Japan Standard Terms of Use (Version 2.0), compatible with CC BY 4.0: https://commons.wikimedia.org/wiki/File:Search_Radar_Detection_Sound.ogg
- Ambient wind: "Wind in Swedish pine forest at 25 mps.ogg", recorded by W.carter, CC BY-SA 4.0: https://commons.wikimedia.org/wiki/File:Wind_in_Swedish_pine_forest_at_25_mps.ogg

The wind clip is converted and trimmed; that audio asset remains under CC BY-SA 4.0 and is credited above. The other sources retain their stated public-domain or attribution terms. Only extracted audio is packaged, not the source videos.

## Scope note
The weapon/turret models are procedural game models, not manufacturer-grade replicas. Audio and visual balance still need device QA.
