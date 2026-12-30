#!/bin/sh
# Signs a built pisar.app for use on the Mac that holds the identity (B-30): an `Apple Development`
# certificate, no notarization, no timestamp, no network.
#
#   app/macos/sign-for-this-mac.sh <pisar.app> [identity]
#
# The identity is a name or a SHA-1 hash from `security find-identity -v -p codesigning`; without one,
# the `Apple Development` identity whose certificate expires last and is not revoked. Compose's own signing cannot take it:
# it puts `Developer ID Application: ` in front of any identity that lacks it.
#
# What it buys is the designated requirement. An ad-hoc bundle is known to the system by its code hash,
# which every build changes; a signed one by its bundle id and the certificate's common name, which a
# rebuild — or a renewed certificate of the same name — keeps. The permission grants are kept against
# that requirement.
#
# The order is the one codesign needs, inside out: the runtime's executables and libraries, the runtime
# bundle, the companion the app carries in its resources, then the app. Each gets the entitlements its
# file names in this directory, and the hardened runtime, as a notarized build would.
set -eu

app=${1:?usage: sign-for-this-mac.sh <pisar.app> [identity]}
here=$(cd "$(dirname "$0")" && pwd)
[ -d "$app/Contents" ] || { echo "not an app bundle: $app" >&2; exit 1; }

# The valid Apple Development identity whose certificate expires last, by its SHA-1 hash. `-v` still lists
# a revoked certificate, marked `(CSSMERR_TP_CERT_REVOKED)` after its name: one revoked on 2026-12-28
# expired last, and a bundle signed with it is refused as malware on every Mac — so any line carrying a
# CSSMERR is passed over.
latest() {
  security find-identity -v -p codesigning | awk '/"Apple Development: / && !/CSSMERR_/{ print $2 }' | while read -r hash; do
    end=$(security find-certificate -a -Z -p -c "Apple Development" | awk -v h="$hash" '/^SHA-1 hash:/{ on = ($3 == h) } on' |
      openssl x509 -noout -enddate | cut -d= -f2)
    printf '%s %s\n' "$(date -j -f '%b %e %T %Y %Z' "$end" +%s)" "$hash"
  done | sort -n | tail -1 | cut -d' ' -f2
}

id=${2:-$(latest)}
[ -n "$id" ] || { echo "no Apple Development identity in the keychain; pass one" >&2; exit 1; }
echo "signing with $id"

# The runtime's legal files come read-only, and `xattr -dr com.apple.quarantine` — what the install
# note asks of a person the image was sent to — cannot clear a file its owner cannot write.
chmod -R u+w "$app"

sign() { codesign --force --options runtime --timestamp=none --entitlements "$here/$1" --sign "$id" "$2"; }

find "$app/Contents/runtime" -type f | while read -r f; do
  if file -b "$f" | grep -q 'Mach-O'; then sign runtime-entitlements.plist "$f"; fi
done
sign runtime-entitlements.plist "$app/Contents/runtime"
companion="$app/Contents/app/resources/pisar-companion"
# Compose drops the companion's executable bit; set before the app is sealed, it lets the app run the
# companion where it is. The copy BundledCompanion makes otherwise inherits the bundle's quarantine
# (the JDK copies by clonefile, extended attributes and all), and on a Mac the image was sent to that
# copy is a quarantined executable outside the bundle its owner allowed.
[ -f "$companion" ] && chmod 755 "$companion" && sign companion-entitlements.plist "$companion"
sign entitlements.plist "$app"

codesign --verify --deep --strict "$app"
codesign -d -r- "$app" 2>&1 | sed -n 's/^designated => /designated: /p' | sed -E 's/"Apple Development: [^"]*"/"Apple Development: …"/'
