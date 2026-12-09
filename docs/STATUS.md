# AndroidPS4 — development status

Last updated: 2026-12-09

## Current milestone — native bootstrap / cloud build

- [x] Clean project repository.
- [x] French browser UI prototype.
- [x] Initial SDL2 native rendering loop and basic joystick/keyboard navigation.
- [x] OpenOrbis package build script.
- [x] GitHub Actions cloud build workflow using the official OpenOrbis toolchain container.
- [ ] Successful cloud compilation and PKG artifact verification.
- [ ] Install and launch test on PS4 14.00 with GoldHEN.
- [ ] Native file picker and persistent APK catalogue.
- [ ] APK manifest parser and ABI inspection.
- [ ] Android runtime (ART/framework/services).
- [ ] Real APK install and launch.

## Important
The native bootstrap is only a development shell. It is not an Android runtime and cannot install or run APKs. A successful build is not equivalent to a successful console test.

## Target hardware
- PS4 CUH-10xx / Aeolia (exact hardware revision needs confirmation)
- Firmware 14.00
- GoldHEN
- DualShock 4
