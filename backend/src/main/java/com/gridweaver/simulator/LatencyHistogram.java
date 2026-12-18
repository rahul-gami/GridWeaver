package com.gridweaver.simulator;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.LongAdder;

/**
 * Fixed-memory, lock-free latency histogram for nanosecond samples.
 *
 * <p>Values below {@value #SUB_BUCKETS} ns are stored exactly. Larger values use logarithmic buckets
 * with {@value #SUB_BUCKETS} linear sub-buckets per power of two, so a reported percentile is at most
 * about 3.2% above the true sample value. Memory use is constant (about 16 KB) regardless of how many
 * samples are recorded, and reading a percentile never copies or sorts the samples. The mean and the
 * maximum are exact.</p>
 */
final class LatencyHistogram {

    private static final int SUB_BITS = 5;
    private static final int SUB_BUCKETS = 1 << SUB_BITS;
    private static final int BUCKET_COUNT = 64 * SUB_BUCKETS;

    private final AtomicLongArray buckets = new AtomicLongArray(BUCKET_COUNT);
    private final LongAdder count = new LongAdder();
    private final LongAdder sumNanos = new LongAdder();
    private final AtomicLong maxNanos = new AtomicLong();

    /** Records one sample. Negative values are treated as zero. */
    void record(long nanos) {
        long value = Math.max(0L, nanos);
        buckets.incrementAndGet(indexOf(value));
        count.increment();
        sumNanos.add(value);
        maxNanos.accumulateAndGet(value, Math::max);
    }

    long count() {
        return count.sum();
    }

    long maxNanos() {
        return maxNanos.get();
    }

    double meanNanos() {
        long samples = count.sum();
        return samples == 0 ? 0.0 : (double) sumNanos.sum() / samples;
    }

    /**
     * Returns the value at the given percentile (0 &lt; percentile &le; 100) in nanoseconds,
     * or 0 when no sample has been recorded.
     */
    long percentileNanos(double percentile) {
        if (percentile <= 0.0 || percentile > 100.0) {
            throw new IllegalArgumentException("percentile must be in (0, 100]");
        }
        long total = 0;
        long[] snapshot = new long[BUCKET_COUNT];
        for (int i = 0; i < BUCKET_COUNT; i++) {
            snapshot[i] = buckets.get(i);
            total += snapshot[i];
        }
        if (total == 0) {
            return 0L;
        }
        long rank = Math.max(1L, (long) Math.ceil(total * percentile / 100.0));
        long seen = 0;
        for (int i = 0; i < BUCKET_COUNT; i++) {
            seen += snapshot[i];
            if (seen >= rank) {
                return Math.min(upperBoundOf(i), maxNanos.get());
            }
        }
        return maxNanos.get();
    }

    private static int indexOf(long value) {
        if (value < SUB_BUCKETS) {
            return (int) value;
        }
        int exponent = 63 - Long.numberOfLeadingZeros(value);
        int sub = (int) ((value >>> (exponent - SUB_BITS)) & (SUB_BUCKETS - 1));
        return (exponent - SUB_BITS + 1) * SUB_BUCKETS + sub;
    }

    private static long upperBoundOf(int index) {
        if (index < SUB_BUCKETS) {
            return index;
        }
        int exponent = index / SUB_BUCKETS + SUB_BITS - 1;
        int sub = index % SUB_BUCKETS;
        int shift = exponent - SUB_BITS;
        long lower = ((long) SUB_BUCKETS + sub) << shift;
        return lower + (1L << shift) - 1L;
    }
}
