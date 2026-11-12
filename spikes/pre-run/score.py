#!/usr/bin/env python3
"""Scores B-34's pre-run. Standard library only.

    python3 score.py wer RESULTS.jsonl             corpus WER of one model and language
    python3 score.py der REF.rttm HYP.rttm         DER with a 0.25 s collar, overlap scored
    python3 score.py --self-test                   planted errors must give the right numbers

Text is compared after the same normalisation on both sides: lower case, ё as е, punctuation removed,
whitespace collapsed. Numbers are not spelled out: a model that writes "2" where the reference says
"два" loses a word, the same for every model.
"""
import itertools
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

def wer(path):
    errors = words = 0
    for line in open(path, encoding="utf-8"):
        d = json.loads(line)
        ref, hyp = norm(d["ref"]), norm(d["hyp"])
        errors += edits(ref, hyp)
        words += len(ref)
    return {"wer": errors / words if words else None, "words": words, "errors": errors}

def rttm(path):
    segs = []
    for line in open(path):
        p = line.split()
        if p and p[0] == "SPEAKER":
            start, dur = float(p[3]), float(p[4])
            segs.append((start, start + dur, p[7]))
    return segs

def der(ref_path, hyp_path, collar=0.25, step=0.01):
    ref, hyp = rttm(ref_path), rttm(hyp_path)
    lo, hi = min(s for s, _, _ in ref), max(e for _, e, _ in ref)
    n = int((hi - lo) / step) + 1
    def frames(segs):
        out = [set() for _ in range(n)]
        for s, e, spk in segs:
            for i in range(max(0, int((s - lo) / step)), min(n, int((e - lo) / step))):
                out[i].add(spk)
        return out
    R, H = frames(ref), frames(hyp)
    skip = [False] * n
    for s, e, _ in ref:
        for b in (s, e):
            for i in range(max(0, int((b - collar - lo) / step)), min(n, int((b + collar - lo) / step))):
                skip[i] = True
    rs, hs = sorted({x for f in R for x in f}), sorted({x for f in H for x in f})
    # Overlap counts between each reference and hypothesis speaker, then the best one-to-one mapping.
    co = {(r, h): 0 for r in rs for h in hs}
    for i in range(n):
        if not skip[i]:
            for r in R[i]:
                for h in H[i]:
                    co[(r, h)] += 1
    best, mapping = -1, {}
    small, large = (rs, hs) if len(rs) <= len(hs) else (hs, rs)
    for perm in itertools.permutations(large, len(small)):
        pairs = list(zip(small, perm)) if small is rs else [(p, s) for s, p in zip(small, perm)]
        score = sum(co[p] for p in pairs)
        if score > best:
            best, mapping = score, dict(pairs)
    miss = fa = conf = total = 0
    for i in range(n):
        if skip[i]:
            continue
        r, h = R[i], H[i]
        total += len(r)
        mapped = {mapping.get(x) for x in r} - {None}
        correct = len(mapped & h)
        miss += max(0, len(r) - len(h))
        fa += max(0, len(h) - len(r))
        conf += min(len(r), len(h)) - correct
    return {"der": (miss + fa + conf) / total, "miss": miss / total, "false_alarm": fa / total, "confusion": conf / total,
            "ref_speakers": len(rs), "hyp_speakers": len(hs)}

def self_test():
    import os, tempfile
    ok = True
    def check(name, got, want):
        nonlocal ok
        good = abs(got - want) < 1e-3
        ok &= good
        print(("ok   " if good else "FAIL ") + f"{name}: {got:.4f} (want {want})")
    with tempfile.TemporaryDirectory() as t:
        p = os.path.join(t, "r.jsonl")
        with open(p, "w") as f:
            f.write(json.dumps({"ref": "переносим релиз на пятницу", "hyp": "Переносим релиз, на пятницу!"}) + "\n")
            f.write(json.dumps({"ref": "ёлка стоит", "hyp": "елка стоит тут"}) + "\n")
        check("WER: punctuation and case free, ё=е, one insertion in six words", wer(p)["wer"], 1 / 6)
        ref, hyp, bad = (os.path.join(t, x) for x in ("ref.rttm", "hyp.rttm", "bad.rttm"))
        line = "SPEAKER m 1 {:.3f} {:.3f} <NA> <NA> {} <NA> <NA>\n"
        with open(ref, "w") as f:
            f.write(line.format(0, 10, "A")); f.write(line.format(10, 10, "B"))
        with open(hyp, "w") as f:
            f.write(line.format(0, 10, "x")); f.write(line.format(10, 10, "y"))
        check("DER: relabelled but identical", der(ref, hyp)["der"], 0.0)
        swapped = os.path.join(t, "swapped.rttm")
        with open(swapped, "w") as f:
            # Labels in the opposite order: the first pairing tried is the wrong one, so only the
            # search for the best mapping makes this 0.
            f.write(line.format(0, 10, "y")); f.write(line.format(10, 10, "x"))
        check("DER: labels in the opposite order, still identical", der(ref, swapped)["der"], 0.0)
        with open(bad, "w") as f:
            f.write(line.format(0, 20, "x"))
        check("DER: one speaker for two, half the time confused", der(ref, bad)["der"], 0.5)
    print("self-test:", "pass" if ok else "FAIL")
    return 0 if ok else 1

if __name__ == "__main__":
    a = sys.argv[1:]
    if a == ["--self-test"]:
        sys.exit(self_test())
    if a and a[0] == "wer":
        print(json.dumps(wer(a[1])))
    elif a and a[0] == "der":
        print(json.dumps(der(a[1], a[2])))
    else:
        print(__doc__, file=sys.stderr); sys.exit(64)
