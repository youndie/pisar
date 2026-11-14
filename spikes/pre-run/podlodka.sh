#!/bin/bash
# B-54: the three transcription candidates on bond005/podlodka_speech, as run.sh runs them on FLEURS.
# The clips and the TSV come from podlodka.py; results land in docs/research/rq3/pre-run/podlodka with
# the transcripts' text stripped (the dataset states no licence), the per-clip numbers kept.
set -uo pipefail
cd "$(dirname "$0")"
C=$HOME/.cache/pisar-research/podlodka
OUT=../../docs/research/rq3/pre-run/podlodka
RAW=${RAW:-$(mktemp -d)}
bin=build/install/pisar-pre-run/bin/pisar-pre-run
mkdir -p "$OUT"
[ -x $bin ] || ./gradlew --no-daemon -q installDist
for m in parakeet gigaam whisper; do
  /usr/bin/time -l "$bin" asr --model $m --lang ru --tsv $C/podlodka.tsv --audio $C/clips --out "$RAW/$m-ru.jsonl" \
    > "$OUT/$m-ru.summary.json" 2> "$OUT/$m-ru.time.txt"
  python3 -I score.py wer "$RAW/$m-ru.jsonl" > "$OUT/$m-ru.wer.json"
  python3 -I podlodka_strip.py "$RAW/$m-ru.jsonl" > "$OUT/$m-ru.clips.jsonl"
  echo "$m $(cat "$OUT/$m-ru.summary.json") $(cat "$OUT/$m-ru.wer.json")"
done
echo "raw transcripts in $RAW"
