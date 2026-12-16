"""B-81's demo call: dialogue.txt spoken by macOS `say` into call.wav and mic.wav, mono 16 kHz, on one
timeline — while one side speaks the other channel is silent, as on a call with headphones.

    python3 make-audio.py <out directory>
"""
import random, subprocess, sys, tempfile, wave
from pathlib import Path

RATE = 16000
out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
lines = [l.strip() for l in (Path(__file__).parent / "dialogue.txt").read_text().splitlines()
         if l.strip() and not l.startswith("#")]
random.seed(81)
chan = {"call": bytearray(), "mic": bytearray()}

def silence(seconds):
    n = int(seconds * RATE) * 2
    for c in chan.values():
        c.extend(b"\0" * n)

with tempfile.TemporaryDirectory() as tmp:
    for i, line in enumerate(lines):
        side, text = (s.strip() for s in line.split(":", 1))
        if side == "pause":
            silence(float(text)); continue
        f = Path(tmp) / f"{i}.wav"
        rate = "175" if side == "call" else "150"
        subprocess.run(["say", "-v", "Milena", "-r", rate, "-o", str(f), f"--data-format=LEI16@{RATE}", text], check=True)
        with wave.open(str(f)) as w:
            assert w.getframerate() == RATE and w.getsampwidth() == 2 and w.getnchannels() == 1
            pcm = w.readframes(w.getnframes())
        chan[side].extend(pcm)
        other = "mic" if side == "call" else "call"
        chan[other].extend(b"\0" * len(pcm))
        silence(random.uniform(0.5, 1.6))
for side, pcm in chan.items():
    with wave.open(str(out / f"{side}.wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(bytes(pcm))
print(f"{len(chan['call']) / 2 / RATE:.1f} s per channel in {out}")
