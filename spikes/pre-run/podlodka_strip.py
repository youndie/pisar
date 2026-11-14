# B-54: one pre-run JSONL with the text taken out — per clip its id, length, reference words, errors,
# and how many of its words are Latin (English terms) or hold a digit, each with how many the model kept.
import json, re, sys, importlib.util, pathlib

sys.dont_write_bytecode = True  # score.py is imported; its tracked .pyc stays as it is

spec = importlib.util.spec_from_file_location("score", pathlib.Path(__file__).with_name("score.py"))
score = importlib.util.module_from_spec(spec)
spec.loader.exec_module(score)
latin = re.compile(r"^[a-z][a-z0-9]*$")
for line in open(sys.argv[1]):
    r = json.loads(line)
    ref, hyp = score.norm(r["ref"]), score.norm(r["hyp"])
    lat = [w for w in ref if latin.match(w)]
    dig = [w for w in ref if re.search(r"\d", w)]
    print(json.dumps({
        "id": r["id"], "seconds": round(r["seconds"], 2), "ms": round(r["ms"], 1),
        "words": len(ref), "errors": score.edits(ref, hyp),
        "latin": len(lat), "latin_kept": sum(w in hyp for w in lat),
        "digits": len(dig), "digits_kept": sum(w in hyp for w in dig),
    }, ensure_ascii=False))
