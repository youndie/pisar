#!/usr/bin/env python3
"""B-77: does live recognition say what the after-stop pipeline says? Standard library only.

    python3 -I compare.py LIVE.jsonl TRANSCRIPT.json      word error rate of the live text per channel,
                                                           the after-stop transcript as the reference
    python3 -I compare.py --self-test

LIVE.jsonl is the spike's --text output; TRANSCRIPT.json the pipeline's transcript.json for the same
recording. Prints numbers only, never text. Normalisation as in spikes/pre-run/score.py: lower case, ё
as е, punctuation removed.
"""
import json
import re
import sys
import unicodedata


def norm(text):
    text = unicodedata.normalize("NFKC", text).lower().replace("ё", "е")
    text = re.sub(r"[^\w\s'-]", " ", text)
    text = re.sub(r"(?<!\w)[-']|[-'](?!\w)", " ", text)
    return text.split()


def edits(ref, hyp):
    prev = list(range(len(hyp) + 1))
    for i, r in enumerate(ref, 1):
        cur = [i] + [0] * len(hyp)
        for j, h in enumerate(hyp, 1):
            cur[j] = min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (r != h))
        prev = cur
    return prev[-1]


CHANNELS = {"call": "call", "mic": "microphone"}


def compare(live_path, transcript_path):
    live = {k: [] for k in CHANNELS}
    for line in open(live_path, encoding="utf-8"):
        d = json.loads(line)
        live[d["ch"]].append((d["start_s"], d["text"]))
    segments = json.load(open(transcript_path, encoding="utf-8"))["segments"]
    out = {}
    for ch, name in CHANNELS.items():
        ref = [w for s in sorted(segments, key=lambda s: s["start"]) if s["channel"] == name for w in norm(s["text"])]
        hyp = [w for _, t in sorted(live[ch]) for w in norm(t)]
        e = edits(ref, hyp)
        out[ch] = {"ref_words": len(ref), "live_words": len(hyp), "edits": e, "wer": round(e / len(ref), 4) if ref else None}
    return out


def self_test():
    assert edits("а б в".split(), "а б в".split()) == 0
    assert edits("а б в".split(), "а в".split()) == 1
    assert edits("а б в".split(), "а х в г".split()) == 2
    assert norm("Ёлка, Ёж!") == ["елка", "еж"]
    print("self-test ok")


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    else:
        print(json.dumps(compare(sys.argv[1], sys.argv[2])))
