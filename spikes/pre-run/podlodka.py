# B-54: unpacks bond005/podlodka_speech into the pre-run's shape. Its parquet files (train, validation;
# test is the same file as validation, byte for byte) are read from DIR; each clip is written to
# DIR/clips as a 16 kHz mono WAV — the dataset's own format, so nothing is resampled — and DIR/podlodka.tsv
# holds one line per clip: episode, file, raw text, normalised text, as FLEURS's TSV does.
#
#   python3 -I podlodka.py ~/.cache/pisar-research/podlodka      # needs pyarrow and ffmpeg
import re, subprocess, sys, pathlib
import pyarrow.parquet as pq

src = pathlib.Path(sys.argv[1])
out = src / "clips"
out.mkdir(exist_ok=True)
rows = []
for split in ["train", "validation"]:
    for i, r in enumerate(pq.read_table(src / f"{split}.parquet").to_pylist()):
        name = f"{split}-{i:03d}-ep{r['episode']}.wav"
        subprocess.run(
            ["ffmpeg", "-loglevel", "error", "-y", "-i", "pipe:0", "-ac", "1", "-ar", "16000", "-sample_fmt", "s16", str(out / name)],
            input=r["audio"]["bytes"],
            check=True,
        )
        raw = r["transcription"].replace("\t", " ").replace("\n", " ")
        norm = re.sub(r"\s+", " ", re.sub(r"[^\w\s]", " ", raw.lower().replace("ё", "е"))).strip()
        rows.append((str(r["episode"]), name, raw, norm))
(src / "podlodka.tsv").write_text("".join("\t".join(row) + "\n" for row in rows))
print(len(rows), "clips")
