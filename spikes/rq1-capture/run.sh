#!/bin/bash
# Runs the harness from its bundle through LaunchServices, so the bundle — not this terminal — is
# the process macOS holds responsible for the permissions. Waits for it to finish, then prints the
# run's events. Every command except `sources` without --out needs --out DIR (an absolute path is
# safest: the bundle does not start in this directory).
#
#   ./run.sh probe --out "$PWD/runs/probe-1"
#   ./run.sh record --out "$PWD/runs/zoom-wired" --seconds 1800 --tap global --tap app:us.zoom.xos
set -euo pipefail
cd "$(dirname "$0")"
app=build/PisarRQ1.app
[ -d "$app" ] || ./build.sh

args=("$@")
for i in "${!args[@]}"; do
  if [ "${args[$i]}" = "--out" ] && [ $((i + 1)) -lt ${#args[@]} ]; then
    out=${args[$((i + 1))]}
    case $out in /*) ;; *) out="$PWD/$out"; args[$((i + 1))]=$out ;; esac
  fi
done

open -W -n "$app" --args "${args[@]}"
if [ -n "${out:-}" ] && [ -f "$out/events.jsonl" ]; then
  cat "$out/events.jsonl"
fi
