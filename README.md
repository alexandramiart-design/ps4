# AndroidPS4

AndroidPS4 is an experimental PS4 homebrew launcher project. The goal is a single installable PS4 PKG with a simple applications library and an Android runtime integrated inside the project.

## Target
- PS4 CUH-10xx / Aeolia (exact hardware revision still to be confirmed)
- Firmware 14.00 and GoldHEN
- French interface and DualShock 4 navigation

## Current implementation
- `prototype/`: browser-based visual reference.
- `native/launcher/main.cpp`: first SDL2 native rendering/input bootstrap.
- `native/build.sh`: OpenOrbis compile and PKG packaging script.
- `.github/workflows/androidps4-build.yml`: cloud build using the official OpenOrbis toolchain container. The PKG is uploaded as a short-lived workflow artifact after a successful build.

## Important limitations
The native bootstrap is not an Android emulator. APK import, manifest parsing, Android ART/framework services, ARM/ARM64 translation, and real APK installation/launch are not implemented. Android apps cannot run on OrbisOS merely because their APK files are copied into the console.

A successful CI build would only prove that the native development package compiles. It does not prove that the package launches on the user's PS4; hardware testing on firmware 14.00 with GoldHEN is still required. Do not treat an untested artifact as a stable release.

## Build
Push changes under `native/` or the workflow file to trigger the cloud build, or run the workflow manually from GitHub Actions. No local OpenOrbis installation is required.