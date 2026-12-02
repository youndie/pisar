#!/bin/sh
# A disk image of a signed pisar.app for people who try it on their own Macs:
# the bundle, a link to /Applications and the install note.
#
#   app/macos/make-dmg.sh <signed pisar.app> <output directory>
#
# The image is named after the product's version (gradle.properties) and the commit it was built from,
# pisar-<version>-<sha>.dmg, so a report names the build it came from. The bundle's own version is the
# installers' one, a first number higher (B-74).
#
# The bundle is signed with an Apple Development identity and not notarized (B-30). On another Mac
# Gatekeeper refuses it until its owner allows it once; the note in the image (dmg/install-ru.txt)
# says how.
set -eu

app=${1:?usage: make-dmg.sh <pisar.app> <output directory>}
out=${2:?usage: make-dmg.sh <pisar.app> <output directory>}
here=$(cd "$(dirname "$0")" && pwd)

codesign --verify --deep --strict "$app" || { echo "$app is not signed whole; build it with make app" >&2; exit 1; }
version=$(sed -n 's/^version=//p' "$here/../../gradle.properties")
sha=$(git -C "$here" rev-parse --short HEAD)
git -C "$here" diff --quiet HEAD || sha="$sha-dirty"
dmg="$out/pisar-$version-$sha.dmg"

stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
ditto "$app" "$stage/pisar.app"
ln -s /Applications "$stage/Applications"
cp "$here/dmg/install-ru.txt" "$stage/Как установить.txt"

mkdir -p "$out"
rm -f "$dmg"
hdiutil create -quiet -volname pisar -srcfolder "$stage" -fs HFS+ -format UDZO -ov "$dmg"
hdiutil verify -quiet "$dmg"
echo "$dmg"
