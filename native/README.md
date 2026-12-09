# AndroidPS4 native bootstrap

This is the first native rendering/bootstrap milestone, not an Android emulator.

- Target: PS4 homebrew package for GoldHEN, initial target firmware 14.00.
- Build: GitHub Actions using the official OpenOrbis toolchain action; no local SDK install required.
- Current code: SDL2 graphics initialization, a simple five-row navigation surface, keyboard/joystick navigation.
- Not implemented: APK parsing/install/launch, Android ART/framework/runtime, ARM translation, streaming DRM.
- The generated package is a development bootstrap only. It must pass CI and be tested on the target PS4 before being called usable.

The workflow uploads the generated PKG as a GitHub Actions artifact. It does not publish an untested release.
