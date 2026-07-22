package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.massign.scanner.burp.HttpSender;
import com.massign.scanner.hackvertor.HackvertorBridge;
import com.massign.scanner.inject.InjectionOptions;
import com.massign.scanner.scan.ScanProgressListener;
import com.massign.scanner.scan.SingleRequestScanner;
import com.massign.scanner.vault.RequestResponseVaultExtractor;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultManager;

import javax.swing.*;
import java.util.List;

public class SingleRequestScanPanel extends AbstractScanPanel {

    private final RequestPreviewPanel requestPreview;
    private final JButton prescanButton = new JButton("Prescan");
    private final JButton fetchButton = new JButton("Fetch");
    private SwingWorker<?, ?> inFlightWorker;

    public SingleRequestScanPanel(MontoyaApi api, VaultManager vaultManager, ResultsPanel resultsPanel,
                                   HackvertorBridge hackvertorBridge, OptionsPanel optionsPanel) {
        super(api, vaultManager, resultsPanel, hackvertorBridge, optionsPanel);
        setBorder(BorderFactory.createTitledBorder("Single"));

        requestPreview = new RequestPreviewPanel(api, "Request");

        prescanButton.setToolTipText("Send the request as-is and record its response as the baseline for Run Scan. Can be clicked repeatedly to refresh the baseline.");
        prescanButton.addActionListener(e -> onPrescan());

        fetchButton.setToolTipText("Send the request to get a fresh response (also refreshing the baseline), then add candidate parameters from both to the vault.");
        fetchButton.addActionListener(e -> onFetch());

        buildCommonChrome(requestPreview, prescanButton, fetchButton, runButton);
    }

    public void setSingleRequest(HttpRequest request) {
        SwingUtilities.invokeLater(() -> {
            if (inFlightWorker != null && !inFlightWorker.isDone()) {
                inFlightWorker.cancel(true);
            }
            requestPreview.setRequest(request);
            setBusyButtonsEnabled(true);
        });
    }

    private void onPrescan() {
        sendBaselineAndThen(null);
    }

    private void onFetch() {
        sendBaselineAndThen(() -> {
            List<VaultEntry> harvested = RequestResponseVaultExtractor.extract(
                    requestPreview.getRequest(), requestPreview.getBaselineResponseIfAny());
            vaultManager.addAll(harvested);
            JOptionPane.showMessageDialog(this,
                    "Added " + harvested.size() + " candidate parameter/value pair(s) to the vault (duplicates skipped). Check the Vault tab.",
                    "Fetch complete", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void sendBaselineAndThen(Runnable onDone) {
        if (!requestPreview.hasRequest()) {
            JOptionPane.showMessageDialog(this, "No request set. Right-click a request and choose \"Send to Massign (Single)\" first.",
                    "No request", JOptionPane.WARNING_MESSAGE);
            return;
        }

        HttpRequest snapshot;
        try {
            snapshot = requestPreview.getRequest();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not read the request from the editor: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        setBusyButtonsEnabled(false);
        HttpRequest requestToSend = snapshot;
        SwingWorker<HttpRequestResponse, Void> worker = new SwingWorker<>() {
            @Override
            protected HttpRequestResponse doInBackground() throws Exception {
                return HttpSender.send(api, requestToSend);
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }

                HttpRequestResponse pair;
                try {
                    pair = get();
                } catch (Exception e) {
                    setBusyButtonsEnabled(true);
                    JOptionPane.showMessageDialog(SingleRequestScanPanel.this,
                            "Failed to send request: " + rootCauseMessage(e), "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                requestPreview.setBaselineResponse(pair.response());
                setBusyButtonsEnabled(true);

                if (onDone != null) {
                    try {
                        onDone.run();
                    } catch (Exception e) {
                        JOptionPane.showMessageDialog(SingleRequestScanPanel.this,
                                "Response received, but fetch failed: " + rootCauseMessage(e), "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        };
        inFlightWorker = worker;
        worker.execute();
    }

    private static String rootCauseMessage(Throwable t) {
        Throwable cause = t.getCause() != null ? t.getCause() : t;
        return cause.getMessage() != null ? cause.getMessage() : cause.toString();
    }

    private void setBusyButtonsEnabled(boolean enabled) {
        prescanButton.setEnabled(enabled);
        fetchButton.setEnabled(enabled);
    }

    @Override
    protected void onRun() {
        if (vaultManager.entries().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vault is empty. Import a JSON wordlist or add entries manually first.",
                    "Empty vault", JOptionPane.WARNING_MESSAGE);
            return;
        }
        HttpResponse baselineResponse = requestPreview.getBaselineResponseIfAny();
        if (baselineResponse == null) {
            JOptionPane.showMessageDialog(this, "No baseline yet. Click \"Prescan\" first to establish one.",
                    "No baseline", JOptionPane.WARNING_MESSAGE);
            return;
        }

        InjectionOptions options = currentOptions();
        long delayMillis = currentDelayMillis();

        beginScan();
        HttpRequest baseRequest = requestPreview.getRequest();
        ScanProgressListener listener = buildListener();
        currentEngine.start(() -> SingleRequestScanner.run(api, baseRequest, baselineResponse, vaultManager.entries(), options,
                delayMillis, hackvertorBridge, currentEngine, listener));
    }
}
