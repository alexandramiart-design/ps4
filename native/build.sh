#!/usr/bin/env bash
set -euo pipefail

: "${OO_PS4_TOOLCHAIN:?OpenOrbis toolchain was not provided by the cloud build action}"
SDK="$OO_PS4_TOOLCHAIN"
BIN="$SDK/bin/linux"
mkdir -p build sce_sys

# Minimal valid PNG placeholder; avoids extra host-side dependencies in the SDK container.
printf '%s' 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jz8sAAAAASUVORK5CYII=' | base64 -d > sce_sys/icon0.png

clang++ --target=x86_64-pc-freebsd12-elf -fPIC -funwind-tables -c \
  -isysroot "$SDK" -isystem "$SDK/include" -isystem "$SDK/include/c++/v1" \
  -o build/main.o launcher/main.cpp

# SDL2's PS4 audio backend references sceAudioOut*; link that SDK library
# after SDL2 so its symbols are resolved from the static archive.
ld.lld -m elf_x86_64 -pie --script "$SDK/link.x" --eh-frame-hdr \
  -L"$SDK/lib" -o build/AndroidPS4.elf build/main.o \
  -lc -lkernel -lc++ -lSceUserService -lSceVideoOut -lScePad \
  -lSceSysmodule -lSDL2 -lSceAudioOut "$SDK/lib/crt1.o"

"$BIN/create-fself" -in=build/AndroidPS4.elf -out=build/AndroidPS4.oelf \
  --eboot "eboot.bin" --paid 0x3800000000000011

"$BIN/PkgTool.Core" sfo_new sce_sys/param.sfo
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo APP_TYPE --type Integer --maxsize 4 --value 1
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo APP_VER --type Utf8 --maxsize 8 --value '0.1.0'
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo ATTRIBUTE --type Integer --maxsize 4 --value 0
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo CATEGORY --type Utf8 --maxsize 4 --value 'gd'
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo CONTENT_ID --type Utf8 --maxsize 48 --value 'IV0000-ANDRPS400_00-ANDROIDPS400000'
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo DOWNLOAD_DATA_SIZE --type Integer --maxsize 4 --value 0
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo SYSTEM_VER --type Integer --maxsize 4 --value 0
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo TITLE --type Utf8 --maxsize 128 --value 'AndroidPS4 Dev'
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo TITLE_ID --type Utf8 --maxsize 12 --value 'ANDRPS400'
"$BIN/PkgTool.Core" sfo_setentry sce_sys/param.sfo VERSION --type Utf8 --maxsize 8 --value '01.00'

"$BIN/create-gp4" -out AndroidPS4.gp4 --content-id=IV0000-ANDRPS400_00-ANDROIDPS400000 \
  --files eboot.bin sce_sys/param.sfo sce_sys/icon0.png
"$BIN/PkgTool.Core" pkg_build AndroidPS4.gp4 .
