#!/bin/sh
# Attaches the release's disk image to its GitHub release (B-74).
#
#   scripts/release-dmg.sh        (or: make release-dmg)
#
# A pushed tag v<version> makes a draft release with the MSI (.github/workflows/release.yaml). The disk
# image is built here, on the owner's Mac, because it is signed with the owner's Apple Development
# identity (`make dmg`, docs/services/app.md §3b), which no runner holds. So this refuses unless HEAD is
# the commit the tag names and the tree is clean: the image has to be the tagged code, as the MSI is.
set -eu

cd "$(dirname "$0")/.."
version=$(sed -n 's/^version=//p' gradle.properties)
tag="v$version"

tagged=$(git rev-parse -q --verify "refs/tags/$tag^{commit}") || { echo "no tag $tag here; git fetch --tags" >&2; exit 1; }
[ "$(git rev-parse HEAD)" = "$tagged" ] || { echo "HEAD is not $tag; git switch --detach $tag first" >&2; exit 1; }
[ -z "$(git status --porcelain --untracked-files=no)" ] || { echo "the tree has changes; the image would not be $tag" >&2; exit 1; }
gh release view "$tag" >/dev/null || { echo "no release $tag: pushing the tag makes it, with the MSI" >&2; exit 1; }

make dmg
built="app/build/dist/pisar-$version-$(git rev-parse --short HEAD).dmg"
asset="app/build/dist/pisar-$version-macos-arm64.dmg"
cp "$built" "$asset"
gh release upload "$tag" "$asset" --clobber
echo "attached $asset to $tag"
