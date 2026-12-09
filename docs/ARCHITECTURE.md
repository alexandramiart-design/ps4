# AndroidPS4 — architecture

## Product shape

A small native PS4 launcher, following a library-first workflow:

1. **Applications** — list imported/installed Android packages.
2. **Installer un APK** — choose an APK from USB or PS4 storage.
3. **Gestionnaire de fichiers** — browse supported storage locations.
4. **Paramètres** — runtime and controller settings.
5. **Informations** — version and diagnostics.

The launcher UI is independent from the Android runtime. The runtime must expose a narrow interface to the launcher:

- enumerate installed packages and metadata;
- install a package from a local APK path;
- launch an installed package;
- uninstall a package;
- report progress and errors.

## Runtime research / major blockers

An APK is not a self-contained executable for OrbisOS. Android apps expect Android framework APIs, ART/Dalvik execution, Android package management, Android system services, and usually ARM/ARM64 native libraries.

The PS4 CPU is x86-64. Many Android APKs contain ARM native code, so a viable runtime needs either binary translation or a carefully selected x86-64-only APK target. AOSP/LineageOS source is useful, but a full Android system image is not directly bootable as a PS4 homebrew process.

Linux projects such as Waydroid rely on Linux kernel facilities and container integration that cannot be assumed on OrbisOS. They are references for component boundaries, not a ready-made port.

## Proposed staged implementation

### Stage 1 — launcher UI (current)
- French menu and controller-oriented layout.
- APK file picker interaction prototype.
- Application library view.
- Clear separation between demo data and real runtime state.

### Stage 2 — native OrbisOS shell
- Reimplement the interface with the OpenOrbis toolchain.
- Add DualShock 4 navigation and file selection.
- Persist app catalogue and imported APK metadata.
- Produce a minimal native PKG without Android execution.

### Stage 3 — APK inspection and package catalogue
- Parse APK manifest and package metadata.
- Validate file structure and report ABI requirements.
- Store APKs in an app-owned directory.
- Do not claim to install or launch until a runtime exists.

### Stage 4 — Android runtime feasibility prototype
- Evaluate AOSP ART and required framework services.
- Determine whether a process/container model can work under OrbisOS.
- Prototype a tiny Android test app, graphics/input/audio integration, and ARM native library strategy.
- Stop or revise the plan if kernel/runtime requirements cannot be met.

### Stage 5 — integrated install/launch lifecycle
- Connect the native launcher to the runtime API.
- Install, list, launch, stop, and uninstall supported APKs.
- Test on a PS4 CUH-10xx running firmware 14.00 with GoldHEN.

## Security and compatibility

- Do not download or bundle proprietary streaming APKs.
- Use only APKs the user is authorized to use.
- Do not bypass DRM, subscription checks, or platform security.
- Streaming services may refuse playback even if their UI starts, due to DRM, Widevine, device certification, or unsupported codecs.
- APK compatibility must be reported per app and ABI.
