import json, sys, math
t = json.load(open(sys.argv[1]))
CUT = 5200.0
V = {v['id']: v['embedding'] for v in t['voices']}
ids = list(V)
def cos(a, b):
    return sum(x*y for x, y in zip(a, b)) / math.sqrt(sum(x*x for x in a) * sum(y*y for y in b))
D = {(a, b): 1 - cos(V[a], V[b]) for a in ids for b in ids}
pre = {i: 0.0 for i in ids}; post = {i: 0.0 for i in ids}
for tr in t['turns']:
    a, b = tr['start'], tr['end']
    pre[tr['voice']] += max(0, min(b, CUT) - a); post[tr['voice']] += max(0, b - max(a, CUT))
host = [(3.4, 69.8), (321.3, 322.7)]
guest = [(160.7,182.9),(184.5,202.1),(202.2,212.5),(214.6,228.6),(228.7,252.3),(273.7,292.1),(292.2,303.7),(323.1,326.4),(326.6,340.2),(340.8,350.4),(350.9,359.2)]
def ov(spans, voices):
    return sum(max(0, min(b, tr['end']) - max(a, tr['start'])) for a, b in spans for tr in t['turns'] if tr['voice'] in voices)
print('pairwise distances of voices with >60 s before the cut:')
big = [i for i in ids if pre[i] > 60]
print('      ' + ' '.join(f'{i[6:]:>5}' for i in big))
for a in big: print(f'{a:>8} ' + ' '.join(f'{D[a,b]:5.2f}' for b in big), f' pre {pre[a]:6.0f} post {post[a]:6.0f}')
def agglo(th, link):
    cl = [[i] for i in ids]
    def d(x, y):
        if link == 'avg':
            w = sum((pre[a]+post[a])*(pre[b]+post[b])*D[a,b] for a in x for b in y); s = sum((pre[a]+post[a])*(pre[b]+post[b]) for a in x for b in y)
            return w / s
        return max(D[a,b] for a in x for b in y)
    while len(cl) > 1:
        best = min(((d(x, y), i, j) for i, x in enumerate(cl) for j, y in enumerate(cl) if i < j))
        if best[0] > th: break
        _, i, j = best; cl[i] = cl[i] + cl[j]; del cl[j]
    return cl
for link in ['avg', 'complete']:
    for th in [0.4, 0.5, 0.55, 0.6, 0.65, 0.7, 0.75, 0.8]:
        cl = agglo(th, link)
        total_pre = sum(pre.values()); total_post = sum(post.values())
        rows = sorted(cl, key=lambda c: -sum(pre[i] + post[i] for i in c))
        desc = []
        for c in rows[:5]:
            p = sum(pre[i] for i in c); q = sum(post[i] for i in c)
            desc.append(f'{p/total_pre*100:3.0f}%/{q/total_post*100:3.0f}%')
        sizes = sorted((sum(pre[i] for i in c) for c in cl), reverse=True)
        two = sum(sizes[:2]) / total_pre
        hm = max(ov(host, set(c)) for c in cl) / sum(b-a for a,b in host)
        gm = max(ov(guest, set(c)) for c in cl) / sum(b-a for a,b in guest)
        same = any(ov(host, set(c)) > 0.5*sum(b-a for a,b in host) and ov(guest, set(c)) > 0.5*sum(b-a for a,b in guest) for c in cl)
        mixed = sum(min(sum(pre[i] for i in c), sum(post[i] for i in c)) for c in cl)
        print(f'{link:8} t={th:.2f} clusters {len(cl):2}  top2 pre {two*100:3.0f}%  host main {hm*100:3.0f}% guest main {gm*100:3.0f}% {"MERGED" if same else "apart "}  cross-cut {mixed:5.0f}s  top (pre/post): {" ".join(desc)}')
print()
postv = [i for i in ids if post[i] > 0]
print('post voices:', {i: round(post[i]) for i in postv})
print('      ' + ' '.join(f'{i[6:]:>5}' for i in postv))
for a in postv: print(f'{a:>8} ' + ' '.join(f'{D[a,b]:5.2f}' for b in postv), ' to podcast min', f"{min(D[a,b] for b in big):.2f}")
for th in [0.3, 0.33, 0.35, 0.38, 0.4, 0.45]:
    cl = agglo(th, 'complete')
    print(th, sorted([sorted(c, key=lambda i: int(i[6:])) for c in cl], key=lambda c: -sum(pre[i]+post[i] for i in c)))
