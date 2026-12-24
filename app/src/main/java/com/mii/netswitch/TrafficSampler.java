package com.mii.netswitch;

import android.net.TrafficStats;
import android.os.SystemClock;

/** Measures current data speed from TrafficStats counters. */
public final class TrafficSampler {
    private long lastRx = -1;
    private long lastTx = -1;
    private long lastTime = 0;

    /** Returns {rxBytesPerSec, txBytesPerSec}. */
    public long[] sample() {
        long rx = TrafficStats.getTotalRxBytes();
        long tx = TrafficStats.getTotalTxBytes();
        long now = SystemClock.elapsedRealtime();
        if (rx < 0 || tx < 0) return new long[]{0, 0};

        if (lastRx < 0) {
            lastRx = rx;
            lastTx = tx;
            lastTime = now;
            return new long[]{0, 0};
        }

        long dt = now - lastTime;
        if (dt <= 0) return new long[]{0, 0};

        long drx = Math.max(0, rx - lastRx);
        long dtx = Math.max(0, tx - lastTx);
        lastRx = rx;
        lastTx = tx;
        lastTime = now;
        return new long[]{drx * 1000 / dt, dtx * 1000 / dt};
    }
}
