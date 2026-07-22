package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import com.massign.scanner.hackvertor.HackvertorBridge;
import com.massign.scanner.inject.InjectionOptions;
import com.massign.scanner.scan.ScanEngine;
import com.massign.scanner.scan.ScanProgressListener;
import com.massign.scanner.scan.ScanResult;
import com.massign.scanner.vault.VaultManager;

import javax.swing.*;
import java.awt.*;

public abstract class AbstractScanPanel extends JPanel {

    protected final MontoyaApi api;
    protected final VaultManager vaultManager;
    protected final ResultsPanel resultsPanel;
    protected final HackvertorBridge hackvertorBridge;
    protected final OptionsPanel optionsPanel;

    protected final JButton runButton = new JButton("Run Scan");

    protected ScanEngine currentEngine;

    protected AbstractScanPanel(MontoyaApi api, VaultManager vaultManager, ResultsPanel resultsPanel,
                                 HackvertorBridge hackvertorBridge, OptionsPanel optionsPanel) {
        this.api = api;
        this.vaultManager = vaultManager;
        this.resultsPanel = resultsPanel;
        this.hackvertorBridge = hackvertorBridge;
        this.optionsPanel = optionsPanel;

        setLayout(new BorderLayout(4, 4));
        runButton.addActionListener(e -> onRun());
    }

    protected final void buildCommonChrome(Component mainContent, JButton... buttonsInOrder) {
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JButton button : buttonsInOrder) {
            topBar.add(button);
        }
        add(topBar, BorderLayout.NORTH);

        add(mainContent, BorderLayout.CENTER);
    }

    protected final InjectionOptions currentOptions() {
        return optionsPanel.currentOptions();
    }

    protected final long currentDelayMillis() {
        return optionsPanel.currentDelayMillis();
    }

    protected abstract void onRun();

    protected final void beginScan() {
        resultsPanel.reset();
        runButton.setEnabled(false);
        currentEngine = new ScanEngine();
    }

    protected final ScanProgressListener buildListener() {
        return new ScanProgressListener() {
            @Override
            public void onStarted(int totalEntries) {
                resultsPanel.setProgress(0, totalEntries);
                resultsPanel.setStatus("Running (0 / " + totalEntries + ")");
            }

            @Override
            public void onResult(ScanResult result) {
                resultsPanel.addResult(result);
            }

            @Override
            public void onEntryCompleted(int completedEntries, int totalEntries) {
                resultsPanel.setProgress(completedEntries, totalEntries);
                resultsPanel.setStatus("Running (" + completedEntries + " / " + totalEntries + ")");
            }

            @Override
            public void onFinished() {
                resultsPanel.setStatus("Finished");
                onScanEnded();
            }

            @Override
            public void onCancelled() {
                resultsPanel.setStatus("Cancelled");
                onScanEnded();
            }

            @Override
            public void onError(Throwable t) {
                resultsPanel.setStatus("Error: " + t.getMessage());
                api.logging().logToError("Mass assignment scan failed", t);
                onScanEnded();
            }
        };
    }

    private void onScanEnded() {
        SwingUtilities.invokeLater(() -> runButton.setEnabled(true));
    }
}
