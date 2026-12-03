package stage1;

import lab3.Schedule;

import java.util.Arrays;

final class Index {
    final int n;
    final int[] fStart;
    final int[] fDep, fArr, fTo, fPrice, fId;
    final int[] pStart;
    final int[] pDep, pArr, pPrice, pId;

    Index(Schedule s) {
        n = s.nAirports;
        int m = s.nFlights;
        int[] from = new int[m], to = new int[m], dep = new int[m], arr = new int[m], price = new int[m];
        for (int i = 0; i < m; i++) {
            from[i] = s.from(i);
            to[i] = s.to(i);
            dep[i] = s.dep(i);
            arr[i] = s.arr(i);
            price[i] = s.price(i);
        }

        long[] keys = new long[m];
        for (int i = 0; i < m; i++) keys[i] = ((long) from[i] << 38) | ((long) dep[i] << 24) | i;

        Arrays.parallelSort(keys);

        fStart = new int[n + 1];
        fDep = new int[m]; fArr = new int[m]; fTo = new int[m]; fPrice = new int[m]; fId = new int[m];

        for (int k = 0; k < m; k++) {
            int id = (int) (keys[k] & 0xFFFFFF);
            fId[k] = id; fDep[k] = dep[id]; fArr[k] = arr[id]; fTo[k] = to[id]; fPrice[k] = price[id];
            fStart[from[id] + 1]++;
        }

        for (int a = 0; a < n; a++) fStart[a + 1] += fStart[a];

        for (int i = 0; i < m; i++) keys[i] = (((long) from[i] * n + to[i]) << 38) | ((long) dep[i] << 24) | i;

        Arrays.parallelSort(keys);
        pStart = new int[n * n + 1];
        pDep = new int[m]; pArr = new int[m]; pPrice = new int[m]; pId = new int[m];

        for (int k = 0; k < m; k++) {
            int id = (int) (keys[k] & 0xFFFFFF);
            pId[k] = id; pDep[k] = dep[id]; pArr[k] = arr[id]; pPrice[k] = price[id];
            pStart[from[id] * n + to[id] + 1]++;
        }

        for (int g = 0; g < n * n; g++) pStart[g + 1] += pStart[g];
    }

    static int lowerBound(int[] a, int lo, int hi, int key) {
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] < key) lo = mid + 1; else hi = mid;
        }
        return lo;
    }
}
