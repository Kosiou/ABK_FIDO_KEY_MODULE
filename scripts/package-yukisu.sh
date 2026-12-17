#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
apk="$root/app/build/outputs/apk/release/app-release-unsigned.apk"
out="$(realpath -m "${1:?expected output directory}")"
mkdir -p "$out"
stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
entry=system/system_ext/app/ABKFido/ABKFido.apk
test -s "$apk"
unzip -tq "$apk"
cp "$apk" "$out/ABKFido-unsigned.apk"
install -Dm644 "$apk" "$stage/$entry"
cp "$root"/yukisu/{customize.sh,module.prop,sepolicy.rule} "$stage/"
cd "$stage"
sh -n customize.sh
zip -q -r "$stage/module.zip" module.prop customize.sh sepolicy.rule system
unzip -tq module.zip
unzip -p module.zip "$entry" | cmp - "$apk"
mv module.zip "$out/ABKFido-YukiSU-unsigned.zip"
