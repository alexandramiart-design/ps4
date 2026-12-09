#!/usr/bin/env bash
set -euo pipefail

: "${OO_PS4_TOOLCHAIN:?OpenOrbis toolchain was not provided by the cloud build action}"
SDK="$OO_PS4_TOOLCHAIN"
mkdir -p build sce_sys

# Locate the packaging utilities instead of assuming a bin/linux subdirectory.
find_tool() {
  local name="$1"
  local found=""
  for root in "$SDK" /opt /usr/local/bin /usr/bin; do
    if [[ -d "$root" ]]; then
      found="$(find "$root" -type f -name "$name" -print -quit 2>/dev/null || true)"
      [[ -n "$found" ]] && { printf '%s\n' "$found"; return 0; }
    fi
  done
  echo "ERROR: OpenOrbis tool '$name' was not found. SDK root: $SDK" >&2
  echo "SDK top-level entries:" >&2
  ls -la "$SDK" >&2 || true
  echo "SDK bin tree:" >&2
  find "$SDK/bin" -maxdepth 3 -type f -printf "%p\\n" >&2 || true
  return 1
}

CREATE_EBOOT="$(find_tool create-eboot)"
CREATE_GP4="${PWD}/tools/create-gp4"
PKGTOOL="$(find_tool PkgTool.Core)"
test -x "$CREATE_GP4" || { echo "ERROR: create-gp4 helper was not built at $CREATE_GP4" >&2; exit 1; }

# Reuse the official OpenOrbis icon template instead of packaging a 1x1 placeholder.
test -s "$SDK/bin/data/icon0.png" || { echo "ERROR: SDK icon0.png template is missing" >&2; exit 1; }
cp "$SDK/bin/data/icon0.png" sce_sys/icon0.png

clang++ --target=x86_64-pc-freebsd12-elf -fPIC -funwind-tables -c \
  -isysroot "$SDK" -isystem "$SDK/include" -isystem "$SDK/include/c++/v1" \
  -o build/main.o launcher/main.cpp

# SDL2's PS4 audio backend references sceAudioOut*; resolve via SceAudioOut.
ld.lld -m elf_x86_64 -pie --script "$SDK/link.x" --eh-frame-hdr \
  -L"$SDK/lib" -o build/AndroidPS4.elf build/main.o \
  -lc -lkernel -lc++ -lSceUserService -lSceVideoOut -lScePad \
  -lSceSysmodule -lSDL2 -lSceAudioOut "$SDK/lib/crt1.o"

# Validate the linked ELF before handing it to OpenOrbis. This makes malformed
# headers/segments visible in the Actions log instead of hiding them behind
# create-eboot's generic FSELF EOF error.
test -s build/AndroidPS4.elf || { echo "ERROR: linker did not produce a non-empty ELF" >&2; exit 1; }
if command -v readelf >/dev/null 2>&1; then
  readelf -h build/AndroidPS4.elf
  readelf -l build/AndroidPS4.elf
else
  echo "WARNING: readelf is unavailable; skipping ELF header diagnostics" >&2
fi

# create-eboot in the v0.5.1 toolchain writes the final SELF to -out.
"$CREATE_EBOOT" -in=build/AndroidPS4.elf -out=eboot.bin \
  --paid 0x3800000000000011 --ptype=fake

test -s eboot.bin || { echo "ERROR: create-eboot did not produce eboot.bin" >&2; exit 1; }

"$PKGTOOL" sfo_new sce_sys/param.sfo
"$PKGTOOL" sfo_setentry sce_sys/param.sfo APP_TYPE --type Integer --maxsize 4 --value 1
"$PKGTOOL" sfo_setentry sce_sys/param.sfo APP_VER --type Utf8 --maxsize 8 --value '0.1.0'
"$PKGTOOL" sfo_setentry sce_sys/param.sfo ATTRIBUTE --type Integer --maxsize 4 --value 0
"$PKGTOOL" sfo_setentry sce_sys/param.sfo CATEGORY --type Utf8 --maxsize 4 --value 'gd'
"$PKGTOOL" sfo_setentry sce_sys/param.sfo CONTENT_ID --type Utf8 --maxsize 48 --value 'IV0000-ANDRPS400_00-ANDROIDPS400000'
"$PKGTOOL" sfo_setentry sce_sys/param.sfo DOWNLOAD_DATA_SIZE --type Integer --maxsize 4 --value 0
"$PKGTOOL" sfo_setentry sce_sys/param.sfo SYSTEM_VER --type Integer --maxsize 4 --value 0
"$PKGTOOL" sfo_setentry sce_sys/param.sfo TITLE --type Utf8 --maxsize 128 --value 'AndroidPS4 Dev'
"$PKGTOOL" sfo_setentry sce_sys/param.sfo TITLE_ID --type Utf8 --maxsize 12 --value 'ANDRPS400'
"$PKGTOOL" sfo_setentry sce_sys/param.sfo VERSION --type Utf8 --maxsize 8 --value '01.00'

"$CREATE_GP4" -out AndroidPS4.gp4 --content-id=IV0000-ANDRPS400_00-ANDROIDPS400000 \
  --files eboot.bin sce_sys/param.sfo sce_sys/icon0.png
"$PKGTOOL" pkg_build AndroidPS4.gp4 .

test -s eboot.bin
test -s sce_sys/param.sfo
test -s sce_sys/icon0.png
pkg="$(find . -maxdepth 1 -type f -name '*.pkg' -print -quit)"
test -n "$pkg" && test -s "$pkg"
echo "PKG created: $pkg"
