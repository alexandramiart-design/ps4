# Native PS4 launcher — implementation plan

This directory is reserved for the OrbisOS-native launcher. No native binary or PKG is included yet.

## Why this is a separate milestone

The current `prototype/index.html` is a browser mock-up. A PS4 PKG needs a native OrbisOS executable, assets, a package manifest, and a valid signing/package workflow for the target homebrew environment.

## Target implementation

- OpenOrbis PS4 Toolchain (SDK and packaging utilities).
- Native C/C++ application using supported Orbis APIs.
- DualShock 4 navigation through the available controller APIs.
- Native rendering of the approved simple launcher UI.
- File browser for user-selected USB/storage paths.
- Persistent catalogue metadata in an application-owned data directory.

## Initial native milestone

Build a minimal app that:
1. launches under GoldHEN on the target firmware;
2. draws a title and a menu;
3. reads DualShock 4 input;
4. opens a file-selection view;
5. exits cleanly.

Only after that milestone should APK parsing and runtime integration begin.

## Required validation

- Confirm exact PS4 model and SoC revision from console system/hardware information. Do not infer the SoC solely from the CUH-10xx family.
- Confirm OpenOrbis toolchain version and SDK compatibility.
- Build an unsigned/homebrew package using the documented toolchain workflow.
- Install and test on the user's own PS4 14.00 with GoldHEN.
- Record logs and build artifacts for each tested revision.

## Not implemented

- Android runtime, ART, Android framework services, package manager.
- APK install/launch.
- ARM/ARM64 binary translation.
- Streaming DRM or Widevine support.

Do not label a package as Android-capable until an Android test APK has been installed and launched successfully on real hardware.
