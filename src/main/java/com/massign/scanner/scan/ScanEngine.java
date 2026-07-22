package com.massign.scanner.scan;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScanEngine {

    private final ExecutorService executor;
    private volatile boolean cancelRequested = false;

    public ScanEngine() {
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "mass-assignment-scan-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public void start(Runnable job) {
        executor.submit(job);
    }

    public void cancel() {
        cancelRequested = true;
    }

    public boolean isCancelled() {
        return cancelRequested;
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    public void sleepDelay(long delayMillis) {
        if (delayMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
