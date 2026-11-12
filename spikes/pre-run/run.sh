#!/bin/bash
# B-34's runs, in order: transcription on FLEURS dev (Russian, English), diarization on three AMI
# meetings. Each run is timed by /usr/bin/time -l for its peak resident memory. Results land in
# docs/research/rq3/pre-run and docs/research/rq4/pre-run; audio never does.
set -uo pipefail
cd "$(dirname "$0")"
C=$HOME/.cache/pisar-research
LIMIT=${LIMIT:-100}
bin=build/install/pisar-pre-run/bin/pisar-pre-run
asr_out=../../docs/research/rq3/pre-run; diar_out=../../docs/research/rq4/pre-run
mkdir -p $asr_out $diar_out
[ -x $bin ] || ./gradlew --no-daemon -q installDist

run() { # name, args...
  local name=$1; shift
  /usr/bin/time -l "$bin" "$@" > "$OUT/$name.summary.json" 2> "$OUT/$name.time.txt"
  local rss; rss=$(awk '/maximum resident set size/ {print $1}' "$OUT/$name.time.txt")
  printf '%s peak_rss_bytes=%s %s\n' "$name" "$rss" "$(cat "$OUT/$name.summary.json")"
}

OUT=$asr_out
for spec in parakeet:ru gigaam:ru whisper:ru parakeet:en whisper:en; do
  m=${spec%%:*}; l=${spec##*:}; dir=$C/fleurs/${l}_$( [ $l = ru ] && echo ru || echo us )
  tsv=$C/fleurs/$( [ $l = ru ] && echo ru_ru || echo en_us ).dev.tsv
  run "$m-$l" asr --model $m --lang $l --tsv $tsv --audio $dir --limit $LIMIT --out $OUT/$m-$l.jsonl
  python3 -I score.py wer $OUT/$m-$l.jsonl > $OUT/$m-$l.wer.json; echo "  wer $(cat $OUT/$m-$l.wer.json)"
done

OUT=$diar_out
for m in ES2004a IS1009a TS3003a; do
  run "$m-auto" diar --wav $C/ami/$m.wav --out $OUT/$m-auto.rttm --threshold 0.5
  python3 -I score.py der $C/ami/$m.rttm $OUT/$m-auto.rttm > $OUT/$m-auto.der.json; echo "  der $(cat $OUT/$m-auto.der.json)"
  run "$m-known" diar --wav $C/ami/$m.wav --out $OUT/$m-known.rttm --speakers 4
  python3 -I score.py der $C/ami/$m.rttm $OUT/$m-known.rttm > $OUT/$m-known.der.json; echo "  der $(cat $OUT/$m-known.der.json)"
done
echo "PRE-RUN DONE"
