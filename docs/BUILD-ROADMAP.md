# Build roadmap — AndroidPS4

## Phase A: Native launcher PKG

Reference build system: OpenOrbis PS4 Toolchain. It supplies the compiler/linker, PS4 ELF conversion tools, and package tooling. The package must contain a valid `eboot.bin`, `sce_sys/param.sfo`, and `sce_sys/icon0.png`, plus any assets required at runtime.

### Acceptance criteria

- [ ] Native OrbisOS executable builds in CI.
- [ ] Package is generated as an installable homebrew PKG.
- [ ] App starts on a real PS4 with GoldHEN.
- [ ] 1080p UI renders without a black screen.
- [ ] DualShock 4 navigation works.
- [ ] USB/storage browser can select an APK.
- [ ] App exits cleanly and can be reopened.

## Phase B: APK catalogue

- [ ] Read APK as ZIP and inspect AndroidManifest.xml.
- [ ] Extract package name, label, version, icon and supported ABI list.
- [ ] Copy APK into the app's managed data directory.
- [ ] Show imported package in the library.
- [ ] Clearly mark packages as imported, not installed/runnable, until runtime integration exists.

## Phase C: Android runtime feasibility

This is the largest unknown. The PS4 homebrew environment is OrbisOS, not a generic Linux distribution. AOSP/LineageOS are source trees, not a ready-to-run app sandbox. Runtime work must investigate:

- ART and Bionic/libc integration against OrbisOS.
- Android framework and Binder-dependent system services.
- Zygote/package-manager lifecycle requirements.
- ARM/ARM64 native library translation for the PS4 x86-64 CPU.
- Graphics, input, audio, storage, permissions and process isolation.
- Kernel features expected by Android and whether they exist or can safely be supplied.

A small native-only Android test app should be the first runtime proof. Streaming apps are not a suitable first test because they add DRM, device certification, Widevine and codec requirements.

## Build references

- OpenOrbis toolchain: https://github.com/OpenOrbis/OpenOrbis-PS4-Toolchain
- OpenOrbis homebrew packaging guide: https://github.com/OpenOrbis/OpenOrbis-PS4-Toolchain/blob/master/docs/MD/Building%20Homebrew.md
- PCPS4 (workflow and launcher inspiration; separate project and license): https://github.com/Skysbed/PCPS4

## Current honest status

The repository currently has a web UI prototype and documentation. No native PS4 binary or PKG has been compiled or hardware-tested yet. Do not install a file represented as a PKG unless a successful build artifact is actually attached to a release.
