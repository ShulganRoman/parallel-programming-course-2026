package stage1;

final class Query {
    static final int MIN_GAP = 60, MAX_GAP = 360, DAY = 1440;

    final Index ix;
    final int from, to;

    final int s1, m;
    final int[] jLo;
    final long[] prefix;
    final long totalPairs;

    final int[] pLo, pHi;

    final Top10 direct = new Top10();
    long directCount;

    Query(Index ix, int from, int to, int day) {
        this.ix = ix;
        this.from = from;
        this.to = to;
        int a0 = ix.fStart[from], a1 = ix.fStart[from + 1];
        s1 = Index.lowerBound(ix.fDep, a0, a1, day * DAY);
        int e1 = Index.lowerBound(ix.fDep, s1, a1, (day + 1) * DAY);
        m = e1 - s1;
        jLo = new int[m];
        prefix = new long[m + 1];

        for (int k = 0; k < m; k++) {
            int i = s1 + k;
            int a = ix.fTo[i];
            int cnt = 0;
            if (a == to) {
                directCount++;
                direct.offer(ix.fPrice[i], ix.fArr[i] - ix.fDep[i], ix.fId[i], -1, -1);
            } else {
                int lo = Index.lowerBound(ix.fDep, ix.fStart[a], ix.fStart[a + 1], ix.fArr[i] + MIN_GAP);
                int hi = Index.lowerBound(ix.fDep, lo, ix.fStart[a + 1], ix.fArr[i] + MAX_GAP + 1);
                jLo[k] = lo;
                cnt = hi - lo;
            }
            prefix[k + 1] = prefix[k] + cnt;
        }

        totalPairs = prefix[m];

        pLo = new int[ix.n];
        pHi = new int[ix.n];

        for (int b = 0; b < ix.n; b++) {
            pLo[b] = ix.pStart[b * ix.n + to];
            pHi[b] = ix.pStart[b * ix.n + to + 1];
        }
    }

    long pairOfFirst(int k) {
        return prefix[k];
    }

    long run(long lo, long hi, Top10 top) {
        if (lo >= hi) return 0;
        final Index x = ix;
        final int[] fDep = x.fDep, fArr = x.fArr, fTo = x.fTo, fPrice = x.fPrice, fId = x.fId;
        final int[] pDep = x.pDep, pArr = x.pArr, pPrice = x.pPrice, pId = x.pId;
        long count = 0;

        int k = upper(prefix, lo) - 1;

        for (; k < m && prefix[k] < hi; k++) {
            long base = prefix[k];
            int jFrom = jLo[k] + (int) (Math.max(lo, base) - base);
            int jTo = jLo[k] + (int) (Math.min(hi, prefix[k + 1]) - base);
            if (jFrom >= jTo) continue;
            int i = s1 + k;
            int d0 = fDep[i], p1 = fPrice[i], id1 = fId[i];

            for (int j = jFrom; j < jTo; j++) {
                int b = fTo[j];
                if (b == from) continue;
                int p2 = p1 + fPrice[j], a2 = fArr[j];
                if (b == to) {
                    count++;
                    if (p2 <= top.worst) top.offer(p2, a2 - d0, id1, fId[j], -1);
                    continue;
                }

                int lo3 = Index.lowerBound(pDep, pLo[b], pHi[b], a2 + MIN_GAP);
                int hi3 = Index.lowerBound(pDep, lo3, pHi[b], a2 + MAX_GAP + 1);

                int id2 = fId[j];

                for (int q = lo3; q < hi3; q++) {
                    int p3 = p2 + pPrice[q];
                    if (p3 <= top.worst) top.offer(p3, pArr[q] - d0, id1, id2, pId[q]);
                }
            }
        }
        return count;
    }

    private static int upper(long[] a, long key) {
        int lo = 0, hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] <= key) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
