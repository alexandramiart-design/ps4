# AndroidPS4

AndroidPS4 is an experimental PS4 homebrew project inspired by the simple library-and-launcher workflow of PCPS4.

## Goal

Build a minimal PS4 application with:
- an **Applications** library;
- **Install APK** file selection/import;
- application metadata and package list;
- launch/remove actions for applications supported by the Android runtime;
- DualShock 4 navigation and a French interface.

## Important technical status

This repository starts with the interface prototype and project architecture. It is **not yet an installable PKG**, and it does not yet execute Android APKs.

A PS4 application cannot run an APK merely by parsing or storing it. A compatible Android userspace/runtime must be ported to OrbisOS, including an ARM/ARM64 execution strategy, Android framework services, graphics/input/audio integration, and package lifecycle support. Android-on-Linux projects are research references, not drop-in PS4 solutions.

The first milestone is the launcher UI and APK library workflow. Runtime integration is a separate engineering milestone and must be validated on real PS4 hardware running firmware 14.00.

## Target

- Console: PS4 CUH-10xx / Aeolia (hardware identification to be confirmed)
- Firmware: 14.00
- Homebrew environment: GoldHEN
- UI language: French
- Controller: DualShock 4

## Repository layout

- `prototype/`: browser preview of the intended launcher interface (visual/interaction prototype only).
- `docs/ARCHITECTURE.md`: runtime and porting plan.
- `docs/STATUS.md`: current milestones and known blockers.

## Build status

No PS4 PKG is produced by this initial commit. Do not install this prototype on a console. A real PKG requires a native OrbisOS application, a compatible toolchain, and on-console testing.

## Inspiration and licensing

The UX goal is inspired by the PCPS4 launcher workflow. AndroidPS4 is a separate project with its own name, assets, and implementation. Do not copy PCPS4 source files or assets without reviewing and complying with their applicable licenses and notices.
