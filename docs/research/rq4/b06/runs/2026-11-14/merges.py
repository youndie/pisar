exec(open('voices.py').read().split("print('pairwise")[0])
cl = [[i] for i in ids]
def d(x, y): return max(D[a,b] for a in x for b in y)
while len(cl) > 1:
    best = min(((d(x, y), i, j) for i, x in enumerate(cl) for j, y in enumerate(cl) if i < j))
    _, i, j = best
    a, b = cl[i], cl[j]
    sa = sum(pre[k]+post[k] for k in a); sb = sum(pre[k]+post[k] for k in b)
    print(f'{best[0]:.3f}  {"+".join(x[6:] for x in a)} ({sa:.0f}s)  <-  {"+".join(x[6:] for x in b)} ({sb:.0f}s)')
    cl[i] = a + b; del cl[j]
