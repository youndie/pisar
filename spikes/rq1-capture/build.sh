#!/bin/bash
# Builds the harness and wraps it in a signed app bundle: build/PisarRQ1.app.
#
# The identity: PISAR_SIGN_ID if set (a name or a SHA-1 from `security find-identity`), else the
# first "Developer ID Application" identity, else the first "Apple Development" one. RQ1 needs a
# signed bundle because the system attributes the capture permission to it (lead L3); RQ2, not this
# script, is where notarization is measured.
set -euo pipefail
cd "$(dirname "$0")"

swift build -c release --product pisar-rq1

app=build/PisarRQ1.app
rm -rf "$app"
mkdir -p "$app/Contents/MacOS"
cp .build/release/pisar-rq1 "$app/Contents/MacOS/"
cp Info.plist "$app/Contents/Info.plist"

identities=$(security find-identity -v -p codesigning)
id=${PISAR_SIGN_ID:-}
if [ -z "$id" ]; then
  id=$(printf '%s\n' "$identities" | awk '/"Developer ID Application/ {print $2; exit}')
fi
if [ -z "$id" ]; then
  id=$(printf '%s\n' "$identities" | awk '/"Apple Development/ {print $2; exit}')
fi
if [ -z "$id" ]; then
  echo "no signing identity: set PISAR_SIGN_ID" >&2
  exit 1
fi

codesign --force --options runtime --timestamp=none --entitlements entitlements.plist --sign "$id" "$app"
codesign --verify --strict --verbose=1 "$app"
echo "built $app"
