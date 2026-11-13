#!/bin/bash
# Runs RQ8's frame arms one after another into OUT (default: docs/research/rq8/runs/<today>).
# Each run opens a 1280 × 800 window for SECONDS (default 20) and closes it; keep the Mac awake,
# on its own display, and leave the window in front. The control D runs first and last: a run in
# which D does not read red has measured nothing.
set -euo pipefail
cd "$(dirname "$0")"
out=${OUT:-../../docs/research/rq8/runs/$(date +%F)}
seconds=${SECONDS_PER_RUN:-20}
mkdir -p "$out"
./gradlew --no-daemon -q classes
runs=${RUNS:-"D:light A:light B:light C:light T:light B:night C:night T:night B:cel C:cel T:cel D:light"}
n=0
for run in $runs; do
  n=$((n + 1))
  arm=${run%%:*}; theme=${run##*:}
  file="$out/frames-$n-$arm-$theme.json"
  ./gradlew --no-daemon -q run --args="frames --arm $arm --theme $theme --seconds $seconds --out $PWD/$file" \
    > "$out/frames-$n-$arm-$theme.log" 2>&1
  printf '%s\n' "$(cat "$file")"
done
