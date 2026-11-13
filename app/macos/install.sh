#!/bin/sh
# Installs a built pisar.app, replacing the one installed (B-31): how an update reaches the owner, who
# builds the app on this Mac (B-30).
#
#   app/macos/install.sh <built pisar.app> [directory, default /Applications]
#
# What an update must keep is the permission grants and the meetings. The meetings live in the data
# directory, outside the bundle, and this script never touches it. The grants are kept against the
# installed app's designated requirement, so a build that does not satisfy it — an ad-hoc build, or one
# signed by another certificate — is refused: installing it would have the system ask again.
# PISAR_INSTALL_ANYWAY=1 installs it all the same.
#
# The new bundle is copied next to the old one first and swapped in with two renames, so a copy that
# fails leaves the installed app as it was; nothing of the old bundle stays inside the new one.
set -eu

new=${1:?usage: install.sh <built pisar.app> [directory]}
dir=${2:-/Applications}
target="$dir/pisar.app"

[ -d "$new/Contents" ] || { echo "not an app bundle: $new" >&2; exit 1; }
codesign --verify --deep --strict "$new" || { echo "$new is not signed whole; build it with make app" >&2; exit 1; }
if pgrep -x pisar >/dev/null; then
  echo "pisar is running; quit it first, so nothing is replaced under it" >&2
  exit 1
fi

if [ -d "$target" ]; then
  installed=$(codesign -d -r- "$target" 2>&1 | sed -n -E 's/^(# )?designated => //p')
  if [ -n "$installed" ] && ! codesign --verify -R "=$installed" "$new" 2>/dev/null; then
    if [ "${PISAR_INSTALL_ANYWAY:-}" != 1 ]; then
      echo "the new build does not satisfy the installed app's designated requirement, so the system" >&2
      echo "would ask for the microphone and audio capture again; PISAR_INSTALL_ANYWAY=1 installs it anyway" >&2
      exit 1
    fi
  fi
fi

mkdir -p "$dir"
rm -rf "$dir/.pisar.app.new" "$dir/.pisar.app.old"
ditto "$new" "$dir/.pisar.app.new"
[ -d "$target" ] && mv "$target" "$dir/.pisar.app.old"
mv "$dir/.pisar.app.new" "$target"
rm -rf "$dir/.pisar.app.old"
codesign --verify --deep --strict "$target"
echo "installed $target"
