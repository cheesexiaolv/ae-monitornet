package com.cheesexiaolv.monitornet.Logic;

import appeng.hooks.ticking.TickHandler;

/**
 * Throughput sample cache: keeps (amount, server tick) samples in a fixed primitive ring buffer
 * and estimates the average per-tick change over a window without per-tick heap allocations.
 *
 * <p>Same arithmetic as Advanced AE's {@code ThroughputCache}; the capacity is a constructor argument.
 *
 * <p>1.21.1 port: unchanged — {@code appeng.hooks.ticking.TickHandler.instance()#getCurrentTick()}
 * still exists in AE2 19.2.17 ({@code appeng/hooks/ticking/TickHandler.java:57,312}).
 */
public class ThroughputCache {

    private final long[] amounts;
    private final long[] timestamps;
    private int head;
    private int count;

    public ThroughputCache(int maxSize) {
        int capacity = Math.max(1, maxSize);
        this.amounts = new long[capacity];
        this.timestamps = new long[capacity];
    }

    public void push(long amount, long timestamp) {
        if (timestamp == 0) return;
        if (this.count > 0 && this.timestamps[this.head] == timestamp) return;

        if (this.count > 0) {
            this.head = (this.head + 1) % this.amounts.length;
        }
        this.amounts[this.head] = amount;
        this.timestamps[this.head] = timestamp;
        if (this.count < this.amounts.length) {
            this.count++;
        }
    }

    public void clear() {
        this.head = 0;
        this.count = 0;
    }

    public int size() {
        return this.count;
    }

    /**
     * Average per-tick change over the last {@code timeLimit_s} seconds (arithmetic mean of
     * adjacent-sample slopes, identical to Advanced AE's {@code ThroughputCache}).
     */
    public double averagePerTick(int timeLimit_s) {
        if (this.count < 2) return 0;

        long now = TickHandler.instance().getCurrentTick();
        long tLimit = now - timeLimit_s * 20L;

        long lastAmount = -1;
        long lastTimestamp = -1;
        double sum = 0;
        int samples = 0;

        int capacity = this.amounts.length;
        for (int i = 0; i < this.count; i++) {
            int idx = (this.head - i + capacity) % capacity;
            long timestamp = this.timestamps[idx];
            if (timestamp < tLimit) break;

            long amount = this.amounts[idx];
            if (lastTimestamp != -1) {
                long timestampDelta = lastTimestamp - timestamp;
                long amountDelta = lastAmount - amount;
                if (timestampDelta > 0) {
                    sum += amountDelta / (double) timestampDelta;
                    samples++;
                }
            }

            lastAmount = amount;
            lastTimestamp = timestamp;
        }

        return samples == 0 ? 0 : sum / (double) samples;
    }
}
