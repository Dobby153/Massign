package com.massign.scanner.scan;

public interface ScanProgressListener {
    void onStarted(int totalEntries);

    void onResult(ScanResult result);

    void onEntryCompleted(int completedEntries, int totalEntries);

    void onFinished();

    void onCancelled();

    void onError(Throwable t);
}
