package stage1;

final class Top10 {
    static final int K = 10;

    final int[] price = new int[K], dur = new int[K], id1 = new int[K], id2 = new int[K], id3 = new int[K];
    int size;
    int worst = Integer.MAX_VALUE;

    void offer(int p, int d, int a, int b, int c) {
        if (size == K) {
            if (!better(p, d, a, b, c, K - 1)) return;
            size--;
        }
        int pos = size;
        while (pos > 0 && better(p, d, a, b, c, pos - 1)) {
            price[pos] = price[pos - 1]; dur[pos] = dur[pos - 1];
            id1[pos] = id1[pos - 1]; id2[pos] = id2[pos - 1]; id3[pos] = id3[pos - 1];
            pos--;
        }
        price[pos] = p; dur[pos] = d; id1[pos] = a; id2[pos] = b; id3[pos] = c;
        size++;
        if (size == K) worst = price[K - 1];
    }

    private boolean better(int p, int d, int a, int b, int c, int i) {
        if (p != price[i]) return p < price[i];
        if (d != dur[i]) return d < dur[i];
        if (a != id1[i]) return a < id1[i];
        if (b != id2[i]) return b < id2[i];
        return c < id3[i];
    }

    void merge(Top10 o) {
        for (int i = 0; i < o.size; i++) offer(o.price[i], o.dur[i], o.id1[i], o.id2[i], o.id3[i]);
    }

    void print(StringBuilder sb) {
        for (int i = 0; i < size; i++) {
            sb.append("  ").append(price[i]).append(' ').append(dur[i]).append(' ').append(id1[i]);
            if (id2[i] >= 0) sb.append('-').append(id2[i]);
            if (id3[i] >= 0) sb.append('-').append(id3[i]);
            sb.append('\n');
        }
    }
}
