# GLOBAL AIR DEFENSE

Native Android OpenGL ES 2.0 air-defence simulation prototype. This branch is intentionally isolated from Nova Keyboard's main branch.

- Touch drag: left drag traverses the turret left; right drag traverses right. Vertical drag adjusts elevation.
- Close first-person weapon view, rotary multi-barrel turret, air tracks and ground installation.
- Five selectable systems: C-RAM Centurion, Phalanx CIWS, Type 1130, Pantsir-S1 and Iron Dome (gameplay variants).
- Landscape Android build. Uses the standalone `global-air-defense` branch.

The current branch is an early native gameplay prototype, not a photorealistic recreation of the reference game. All final 3D models, licensed recorded audio, target behavior, lighting and on-device testing must be validated before calling it a final release.


Build fix: renderer uses float-safe transforms and direct-left drag direction.
