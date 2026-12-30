import java.lang.management.*;
import java.util.*;

public class MeasureGC {
    static byte[][] live;
    static volatile byte[] sink;

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("Usage: java MeasureGC <liveMB> <rateMBps> <seconds>");
            System.exit(1);
        }
        int liveMB = Integer.parseInt(args[0]);
        int targetRateMBps = Integer.parseInt(args[1]);
        int seconds = Integer.parseInt(args[2]);

        int slots = liveMB * 1024;
        live = new byte[slots][];
        for (int i = 0; i < slots; i++) {
            live[i] = new byte[1000];
        }
        System.gc();

        SplittableRandom rng = new SplittableRandom(42);
        long pauseBeforeMs = totalPauseMs();
        long startNs = System.nanoTime();
        long endNs = startNs + seconds * 1_000_000_000L;
        long allocatedKB = 0;
        int step = 0;

        while (System.nanoTime() < endNs) {
            for (int i = 0; i < 1024; i++) {
                byte[] block = new byte[1000];
                if (++step == 10) {
                    step = 0;
                    live[rng.nextInt(slots)] = block;
                } else {
                    sink = block;
                }
            }
            allocatedKB += 1024;
            long expectedNs = (allocatedKB * 1_000_000_000L) / (targetRateMBps * 1024L);
            long elapsedNs = System.nanoTime() - startNs;
            if (expectedNs > elapsedNs) {
                long sleepMs = (expectedNs - elapsedNs) / 1_000_000L;
                if (sleepMs > 0) {
                    Thread.sleep(sleepMs);
                }
            }
        }

        double elapsedSec = (System.nanoTime() - startNs) / 1_000_000_000.0;
        long pauseMs = totalPauseMs() - pauseBeforeMs;
        double actualRateMBps = (allocatedKB / 1024.0) / elapsedSec;
        double pausePct = (pauseMs / (elapsedSec * 1000.0)) * 100.0;

        System.out.printf(
            Locale.ROOT,
            "live=%dMB allocated=%.0fMB/s GC pauses=%.1f%% of the time%n",
            liveMB, actualRateMBps, pausePct
        );
    }

    private static long totalPauseMs() {
        long sum = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            long t = bean.getCollectionTime();
            if (t > 0) {
                sum += t;
            }
        }
        return sum;
    }
}
