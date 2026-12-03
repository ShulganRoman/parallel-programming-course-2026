package stage1;

import lab3.Schedule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class Main {
    static void main(String[] args) throws IOException {
        String mode = "seq";
        int threads = Runtime.getRuntime().availableProcessors();
        long threshold = 1024;
        int warmup = 0, repeat = 1;
        boolean stats = false;
        Set<Integer> only = null;
        Path schedulePath = Path.of("../data/schedule.bin"), queriesPath = Path.of("../data/queries.txt");
        for (int a = 0; a < args.length; a++) {
            switch (args[a]) {
                case "--mode" -> mode = args[++a];
                case "--threads" -> threads = Integer.parseInt(args[++a]);
                case "--threshold" -> threshold = Long.parseLong(args[++a]);
                case "--warmup" -> warmup = Integer.parseInt(args[++a]);
                case "--repeat" -> repeat = Integer.parseInt(args[++a]);
                case "--stats" -> stats = true;
                case "--only" -> {
                    only = new HashSet<>();
                    for (String s : args[++a].split(",")) only.add(Integer.parseInt(s.trim()));
                }
                case "--schedule" -> schedulePath = Path.of(args[++a]);
                case "--queries" -> queriesPath = Path.of(args[++a]);
                default -> throw new IllegalArgumentException("unknown option " + args[a]);
            }
        }

        long t0 = System.nanoTime();
        Schedule schedule = Schedule.open(schedulePath);
        Index index = new Index(schedule);
        System.err.printf("# index built in %d ms; mode=%s threads=%d threshold=%d P=%d%n",
                (System.nanoTime() - t0) / 1_000_000, mode, threads, threshold, Runtime.getRuntime().availableProcessors());

        Solvers.Solver solver = switch (mode) {
            case "seq" -> new Solvers.Sequential();
            case "threads" -> new Solvers.StaticThreads(threads);
            case "forkjoin" -> new Solvers.ForkJoin(threads, threshold);
            default -> throw new IllegalArgumentException("unknown mode " + mode);
        };

        List<String> lines = Files.readAllLines(queriesPath);
        int qn = 0;
        for (String line : lines) {
            if (line.isBlank()) continue;
            qn++;
            if (only != null && !only.contains(qn)) continue;
            String[] f = line.trim().split("\\s+");
            int from = schedule.airportId(f[0]), to = schedule.airportId(f[1]), day = Integer.parseInt(f[2]);

            Solvers.Result r = null;
            double[] ms = new double[repeat];
            for (int run = 0; run < warmup + repeat; run++) {
                long s = System.nanoTime();
                r = solver.solve(new Query(index, from, to, day));
                double el = (System.nanoTime() - s) / 1e6;
                if (run >= warmup) ms[run - warmup] = el;
            }
            Arrays.sort(ms);
            double median = ms[repeat / 2];

            StringBuilder sb = new StringBuilder();
            sb.append(String.format(Locale.ROOT, "Q%d %s %s %d count=%d ms=%.1f%n", qn, f[0], f[1], day, r.count, median));
            r.top.print(sb);
            System.out.print(sb);
            System.out.flush();

            if (stats) printStats(qn, r);
        }
        solver.close();
    }

    private static void printStats(int qn, Solvers.Result r) {
        List<String> parts = new ArrayList<>();
        long maxNs = 0, sumNs = 0;
        for (int t = 0; t < r.routesPerThread.length; t++) {
            parts.add(String.format(Locale.ROOT, "t%d=%d/%.1fms", t, r.routesPerThread[t], r.nanosPerThread[t] / 1e6));
            maxNs = Math.max(maxNs, r.nanosPerThread[t]);
            sumNs += r.nanosPerThread[t];
        }
        double avg = (double) sumNs / Math.max(1, r.nanosPerThread.length);
        System.err.printf(Locale.ROOT, "# Q%d per-thread routes/time: %s | max/avg time = %.2f%n",
                qn, String.join(" ", parts), maxNs / Math.max(1.0, avg));
    }
}
