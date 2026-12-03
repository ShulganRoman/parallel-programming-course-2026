package stage1;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.RecursiveTask;

final class Solvers {
    private Solvers() {}

    static final class Result {
        final Top10 top;
        final long count;
        final long[] routesPerThread, nanosPerThread;

        Result(Top10 top, long count, long[] routes, long[] nanos) {
            this.top = top; this.count = count; this.routesPerThread = routes; this.nanosPerThread = nanos;
        }
    }

    interface Solver {
        Result solve(Query q);
        default void close() {}
    }

    static final class Sequential implements Solver {
        @Override public Result solve(Query q) {
            long t0 = System.nanoTime();
            Top10 top = new Top10();
            top.merge(q.direct);
            long count = q.directCount + q.run(0, q.totalPairs, top);
            return new Result(top, count, new long[] {count}, new long[] {System.nanoTime() - t0});
        }
    }

    static final class StaticThreads implements Solver {
        private final int threads;

        StaticThreads(int threads) { this.threads = threads; }

        @Override public Result solve(Query q) {
            Top10[] tops = new Top10[threads];
            long[] counts = new long[threads], nanos = new long[threads];
            Thread[] ts = new Thread[threads];
            for (int t = 0; t < threads; t++) {
                final int id = t;
                long lo = q.pairOfFirst((int) ((long) q.m * t / threads));
                long hi = q.pairOfFirst((int) ((long) q.m * (t + 1) / threads));
                ts[t] = Thread.ofPlatform().start(() -> {
                    long t0 = System.nanoTime();
                    Top10 top = new Top10();
                    counts[id] = q.run(lo, hi, top);
                    tops[id] = top;
                    nanos[id] = System.nanoTime() - t0;
                });
            }
            Top10 top = new Top10();
            top.merge(q.direct);
            long count = q.directCount;
            for (int t = 0; t < threads; t++) {
                try {
                    ts[t].join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
                top.merge(tops[t]);
                count += counts[t];
            }
            return new Result(top, count, counts, nanos);
        }
    }

    static final class ForkJoin implements Solver {
        private static final int SLOTS = 1024;
        private final ForkJoinPool pool;
        private final long threshold;

        ForkJoin(int threads, long threshold) {
            this.threshold = Math.max(1, threshold);
            this.pool = new ForkJoinPool(threads);
        }

        @Override public Result solve(Query q) {
            long[] routes = new long[SLOTS], nanos = new long[SLOTS];
            Part p = pool.invoke(new Task(q, 0, q.totalPairs, threshold, routes, nanos));
            Top10 top = new Top10();
            top.merge(q.direct);
            top.merge(p.top);
            int used = 0;
            for (int w = 0; w < SLOTS; w++) if (nanos[w] > 0) { routes[used] = routes[w]; nanos[used] = nanos[w]; used++; }
            return new Result(top, q.directCount + p.count,
                    java.util.Arrays.copyOf(routes, used), java.util.Arrays.copyOf(nanos, used));
        }

        @Override public void close() { pool.shutdown(); }

        private record Part(Top10 top, long count) {}

        private static final class Task extends RecursiveTask<Part> {
            private final Query q;
            private final long lo, hi, threshold;
            private final long[] routes, nanos;

            Task(Query q, long lo, long hi, long threshold, long[] routes, long[] nanos) {
                this.q = q; this.lo = lo; this.hi = hi; this.threshold = threshold;
                this.routes = routes; this.nanos = nanos;
            }

            @Override protected Part compute() {
                if (hi - lo <= threshold) {
                    long t0 = System.nanoTime();
                    Top10 top = new Top10();
                    long c = q.run(lo, hi, top);
                    int w = ((ForkJoinWorkerThread) Thread.currentThread()).getPoolIndex();
                    if (w < SLOTS) {
                        routes[w] += c;
                        nanos[w] += System.nanoTime() - t0;
                    }
                    return new Part(top, c);
                }
                long mid = (lo + hi) >>> 1;
                Task left = new Task(q, lo, mid, threshold, routes, nanos);
                Task right = new Task(q, mid, hi, threshold, routes, nanos);
                left.fork();
                Part r = right.compute();
                Part l = left.join();
                l.top.merge(r.top);
                return new Part(l.top, l.count + r.count);
            }
        }
    }
}
