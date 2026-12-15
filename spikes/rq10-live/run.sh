#!/bin/bash
# B-77's runs (RQ10). Logs land in docs/research/rq10/<run>/: per piece, per second, the thermal state
# every 10 s and a summary. Audio and text never do; --text goes to a file outside the repository.
#
#   run.sh call <name>                 tail the recording pisar is making now (start it first)
#   run.sh stand <name> <call.wav> [<mic.wav>] [speed]
#                                      replay a WAV pair as the app writes it, at speed (1 = real time)
#
# THREADS=<n> sets the recognizer's threads (the product's default is 4). TEXT=<file outside the repo> keeps
# the recognized text for comparing with the after-stop pipeline; REC=<dir> keeps a stand run's recording there.
set -euo pipefail
cd "$(dirname "$0")"
bin=build/install/pisar-rq10-live/bin/pisar-rq10-live
[ -x $bin ] || ./gradlew --no-daemon -q installDist
mode=${1:?call or stand}; name=${2:?a run name}
out=../../docs/research/rq10/$name
mkdir -p "$out"
threads=${THREADS:-4}
text=(); [ -z "${TEXT:-}" ] || text=(--text "$TEXT")

therm() { # the thermal state, every 10 s, until the file named by $1 exists
  while [ ! -f "$1" ]; do
    printf '%s %s\n' "$(date +%s)" "$(pmset -g therm | tr -s ' \n' ' ')" >> "$out/therm.log"
    sleep 10
  done
}

case $mode in
call)
  recs="$HOME/Library/Application Support/pisar/recordings"
  rec=$(ls -td "$recs"/*/ | head -1)
  [ ! -f "$rec/end.json" ] || { echo "the newest recording, $rec, has ended: start a recording first" >&2; exit 1; }
  echo "tailing $rec"
  therm "$out/summary.json" &
  JAVA_OPTS=--enable-native-access=ALL-UNNAMED $bin tail --dir "$rec" --log "$out" --threads "$threads" ${text[@]+"${text[@]}"} 2> >(grep -v -i resampler >&2)
  ;;
stand)
  wav=${3:?call.wav}; mic=${4:-}; speed=${5:-1}
  rec=${REC:-$(mktemp -d)/rec}
  therm "$out/summary.json" &
  JAVA_OPTS=--enable-native-access=ALL-UNNAMED $bin tail --dir "$rec" --log "$out" --threads "$threads" ${text[@]+"${text[@]}"} 2> >(grep -v -i resampler >&2) &
  sleep 2
  $bin replay --call "$wav" ${mic:+--mic "$mic"} --dir "$rec" --speed "$speed"
  wait
  [ -n "${REC:-}" ] || rm -rf "$(dirname "$rec")"
  ;;
esac
echo "RQ10 RUN DONE: $out/summary.json"
