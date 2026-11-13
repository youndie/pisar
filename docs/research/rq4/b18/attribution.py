"""Share of call-segment time given to the right speaker (B-18): voices mapped one to one onto the
reference's speakers, the mapping that maximises the overlap, as DER maps them; a voice left without a
speaker counts as wrong; time where the reference has nobody is left out. Standard library only.

    python3 attribution.py TRANSCRIPT.json REFERENCE.rttm
"""
import itertools, json, sys
from collections import defaultdict
def ref(path):
    out = []
    for line in open(path):
        p = line.split()
        out.append((float(p[3]), float(p[3]) + float(p[4]), p[7]))
    return out
def overlap(a0, a1, b0, b1): return max(0.0, min(a1, b1) - max(a0, b0))
t = json.load(open(sys.argv[1])); r = ref(sys.argv[2])
segs = [s for s in t["segments"] if s["channel"] == "call"]
by = defaultdict(lambda: defaultdict(float)); spoken = 0.0; unattributed = 0.0
for s in segs:
    for (a, b, who) in r:
        o = overlap(s["start"], s["end"], a, b)
        if o > 0:
            if s.get("speaker") is None: unattributed += o
            else: by[s["speaker"]][who] += o
voices = sorted(by); people = sorted({who for (_, _, who) in r})
best, mapping = -1.0, {}
for perm in itertools.permutations(people + [None] * max(0, len(voices) - len(people)), len(voices)):
    score = sum(by[v].get(p, 0.0) for v, p in zip(voices, perm) if p)
    if score > best: best, mapping = score, {v: p for v, p in zip(voices, perm)}
right = best; total = sum(sum(w.values()) for w in by.values())
print(json.dumps({"right_share": right / total, "unattributed_share": unattributed / (total + unattributed),
                  "mapping": mapping, "segments": len(segs)}))
