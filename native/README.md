# Native PS4 launcher — bootstrap

The native directory now contains the first SDL2 rendering/input bootstrap and a cloud PKG build script.

## Cloud build
GitHub Actions uses the official `openorbisofficial/toolchain:v0.5.1` container. No local SDK installation is required. The workflow uploads the generated development PKG as an Actions artifact only after a successful build.

## Implemented in this milestone
- SDL2 video initialization and software renderer.
- Basic five-row menu surface.
- Keyboard and joystick hat navigation.
- PKG metadata and icon generation in the build script.

## Not implemented
- Production-ready menu typography and complete navigation.
- Native USB/PS4 storage file picker.
- APK manifest parsing, installation, or launch.
- Android runtime, ART, Android framework services, or ARM/ARM64 binary translation.
- Streaming DRM/Widevine support.

## Validation
A successful cloud build is only a compile/package check. The package must still be installed and tested on the target PS4 CUH-10xx, firmware 14.00, with GoldHEN. Do not label it Android-capable until an Android test APK has been installed and launched successfully on real hardware.
