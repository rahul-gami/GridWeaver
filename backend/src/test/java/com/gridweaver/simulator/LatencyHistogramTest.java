package com.gridweaver.simulator;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LatencyHistogramTest {

    @Test
    void reportsZerosWhenNoSampleWasRecorded() {
        LatencyHistogram histogram = new LatencyHistogram();

        assertThat(histogram.count()).isZero();
        assertThat(histogram.maxNanos()).isZero();
        assertThat(histogram.meanNanos()).isZero();
        assertThat(histogram.percentileNanos(95.0)).isZero();
    }

    @Test
    void keepsCountMeanAndMaximumExact() {
        LatencyHistogram histogram = new LatencyHistogram();
        histogram.record(1_000);
        histogram.record(2_000);
        histogram.record(9_000);

        assertThat(histogram.count()).isEqualTo(3);
        assertThat(histogram.maxNanos()).isEqualTo(9_000);
        assertThat(histogram.meanNanos()).isEqualTo(4_000.0);
    }

    @Test
    void treatsNegativeSamplesAsZeroAndStoresSmallValuesExactly() {
        LatencyHistogram histogram = new LatencyHistogram();
        histogram.record(5);
        histogram.record(7);
        histogram.record(-3);

        assertThat(histogram.count()).isEqualTo(3);
        assertThat(histogram.percentileNanos(100.0)).isEqualTo(7);
    }

    @Test
    void percentilesStayWithinAboutThreePercentOfTheExactValue() {
        LatencyHistogram histogram = new LatencyHistogram();
        Random random = new Random(42);
        long[] samples = new long[100_000];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (long) (Math.exp(random.nextDouble() * 18) * 100);
            histogram.record(samples[i]);
        }
        Arrays.sort(samples);

        for (double percentile : new double[]{50.0, 95.0, 99.0, 100.0}) {
            long exact = samples[(int) Math.ceil(samples.length * percentile / 100.0) - 1];
            long reported = histogram.percentileNanos(percentile);

            assertThat(reported).as("p%s must not under-report", percentile).isGreaterThanOrEqualTo(exact);
            assertThat((reported - exact) / (double) exact)
                    .as("p%s relative error", percentile)
                    .isLessThanOrEqualTo(0.0325);
        }
    }

    @Test
    void rejectsPercentilesOutsideTheValidRange() {
        LatencyHistogram histogram = new LatencyHistogram();

        assertThatThrownBy(() -> histogram.percentileNanos(0.0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> histogram.percentileNanos(100.5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void staysConsistentUnderConcurrentRecording() throws Exception {
        LatencyHistogram histogram = new LatencyHistogram();
        int writers = 8;
        int samplesPerWriter = 10_000;

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int writer = 0; writer < writers; writer++) {
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < samplesPerWriter; i++) {
                        histogram.record(1_000 + i);
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        }

        assertThat(histogram.count()).isEqualTo((long) writers * samplesPerWriter);
        assertThat(histogram.maxNanos()).isEqualTo(1_000 + samplesPerWriter - 1);
    }
}
