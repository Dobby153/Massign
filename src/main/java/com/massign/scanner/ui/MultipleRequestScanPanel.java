package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.massign.scanner.burp.HttpSender;
import com.massign.scanner.chain.ExtractionRule;
import com.massign.scanner.chain.StepChainApplier;
import com.massign.scanner.chain.StepChainer;
import com.massign.scanner.hackvertor.HackvertorBridge;
import com.massign.scanner.inject.InjectionOptions;
import com.massign.scanner.scan.MultipleRequestScanner;
import com.massign.scanner.scan.ScanProgressListener;
import com.massign.scanner.vault.RequestResponseVaultExtractor;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultManager;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public class MultipleRequestScanPanel extends AbstractScanPanel {

    private final JTabbedPane stepTabs = new JTabbedPane();
    private final List<RequestPreviewPanel> stepPreviews = new ArrayList<>();
    private final List<StepExtractionRulesPanel> stepExtractionPanels = new ArrayList<>();
    private final List<JLabel> stepUsedLabels = new ArrayList<>();
    private final JButton prescanButton = new JButton("Prescan");
    private final JButton fetchButton = new JButton("Fetch");
    private SwingWorker<?, ?> inFlightWorker;

    public MultipleRequestScanPanel(MontoyaApi api, VaultManager vaultManager, ResultsPanel resultsPanel,
                                     HackvertorBridge hackvertorBridge, OptionsPanel optionsPanel) {
        super(api, vaultManager, resultsPanel, hackvertorBridge, optionsPanel);
        setBorder(BorderFactory.createTitledBorder("Multiple"));

        rebuildStepPreviews();
        optionsPanel.addMultipleStepCountChangeListener(this::rebuildStepPreviews);

        prescanButton.setToolTipText("Send step 1 through step N as-is, in order, and record each step's response. The last step's response becomes the baseline for Run Scan. Can be clicked repeatedly to refresh the baseline.");
        prescanButton.addActionListener(e -> onPrescan());

        fetchButton.setToolTipText("Send all steps to get fresh responses (also refreshing the baseline), then add candidate parameters from all of them to the vault.");
        fetchButton.addActionListener(e -> onFetch());

        buildCommonChrome(stepTabs, prescanButton, fetchButton, runButton);
    }

    private void rebuildStepPreviews() {
        int desired = optionsPanel.multipleStepCount();
        cancelInFlightWorker();

        List<HttpRequest> preservedRequests = new ArrayList<>();
        List<List<ExtractionRule>> preservedRules = new ArrayList<>();
        for (int i = 0; i < stepPreviews.size(); i++) {
            RequestPreviewPanel p = stepPreviews.get(i);
            preservedRequests.add(p.hasRequest() ? p.getRequest() : null);
            preservedRules.add(stepExtractionPanels.get(i).rules());
        }

        int previouslySelected = stepTabs.getSelectedIndex();

        stepPreviews.clear();
        stepExtractionPanels.clear();
        stepUsedLabels.clear();
        stepTabs.removeAll();
        for (int i = 0; i < desired; i++) {
            String label = stepLabel(i, desired);
            RequestPreviewPanel preview = new RequestPreviewPanel(api, label);
            stepPreviews.add(preview);

            StepExtractionRulesPanel extractionPanel = new StepExtractionRulesPanel(new StepExtractionRulesPanel.RequestResponseSource() {
                @Override
                public String currentRequestText() {
                    return preview.hasRequest() ? preview.getRequest().toString() : null;
                }

                @Override
                public String currentResponseText() {
                    HttpResponse baseline = preview.getBaselineResponseIfAny();
                    return baseline == null ? null : baseline.toString();
                }
            });
            stepExtractionPanels.add(extractionPanel);

            JLabel usedLabel = new JLabel(" ");
            usedLabel.setFont(usedLabel.getFont().deriveFont(Font.ITALIC));
            stepUsedLabels.add(usedLabel);

            JPanel topArea = new JPanel(new BorderLayout(2, 2));
            topArea.add(extractionPanel, BorderLayout.NORTH);
            topArea.add(usedLabel, BorderLayout.SOUTH);

            JPanel stepContent = new JPanel(new BorderLayout(2, 2));
            stepContent.add(topArea, BorderLayout.NORTH);
            stepContent.add(preview, BorderLayout.CENTER);

            stepTabs.addTab(label, stepContent);
        }
        for (int i = 0; i < Math.min(preservedRequests.size(), desired); i++) {
            HttpRequest req = preservedRequests.get(i);
            if (req != null) {
                stepPreviews.get(i).setRequest(req);
            }
            List<ExtractionRule> rules = preservedRules.get(i);
            if (rules != null && !rules.isEmpty()) {
                stepExtractionPanels.get(i).setRules(rules);
            }
        }

        if (previouslySelected >= 0 && previouslySelected < desired) {
            stepTabs.setSelectedIndex(previouslySelected);
        }

        stepTabs.revalidate();
        stepTabs.repaint();
        setBusyButtonsEnabled(true);
    }

    private static String stepLabel(int index, int total) {
        if (index == 0) {
            return "Step 1 (mutate)";
        }
        if (index == total - 1) {
            return "Step " + total + " (verify)";
        }
        return "Step " + (index + 1);
    }

    public void setMultipleStepRequest(int stepIndex, HttpRequest request) {
        SwingUtilities.invokeLater(() -> {
            if (stepIndex < 0 || stepIndex >= stepPreviews.size()) {
                return;
            }
            cancelInFlightWorker();
            stepPreviews.get(stepIndex).setRequest(request);
            stepExtractionPanels.get(stepIndex).refreshPreviews();
            stepTabs.setSelectedIndex(stepIndex);
            setBusyButtonsEnabled(true);
        });
    }

    public int multipleStepCount() {
        return optionsPanel.multipleStepCount();
    }

    private void cancelInFlightWorker() {
        if (inFlightWorker != null && !inFlightWorker.isDone()) {
            inFlightWorker.cancel(true);
        }
    }

    private void onPrescan() {
        sendStepsAndThen(null);
    }

    private void onFetch() {
        sendStepsAndThen(pairs -> {
            List<VaultEntry> harvested = new ArrayList<>();
            for (HttpRequestResponse pair : pairs) {
                harvested.addAll(RequestResponseVaultExtractor.extract(pair.request(), pair.response()));
            }
            vaultManager.addAll(harvested);
            JOptionPane.showMessageDialog(this,
                    "Added " + harvested.size() + " candidate parameter/value pair(s) to the vault (duplicates skipped). Check the Vault tab.",
                    "Fetch complete", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void sendStepsAndThen(Consumer<List<HttpRequestResponse>> onDone) {
        for (RequestPreviewPanel preview : stepPreviews) {
            if (!preview.hasRequest()) {
                JOptionPane.showMessageDialog(this, "All " + stepPreviews.size() + " step request(s) are required.",
                        "Missing request", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        List<HttpRequest> snapshots;
        List<List<ExtractionRule>> rulesPerStep;
        try {
            snapshots = stepPreviews.stream().map(RequestPreviewPanel::getRequest).toList();
            rulesPerStep = stepExtractionPanels.stream().map(StepExtractionRulesPanel::rules).toList();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not read the request(s) from the editors: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        setBusyButtonsEnabled(false);
        SwingWorker<List<HttpRequestResponse>, Void> worker = new SwingWorker<>() {
            private List<Map<String, String>> appliedPerStep;

            @Override
            protected List<HttpRequestResponse> doInBackground() throws Exception {
                List<HttpRequestResponse> pairs = new ArrayList<>();
                appliedPerStep = new ArrayList<>();
                Map<String, String> captured = new LinkedHashMap<>();
                for (int i = 0; i < snapshots.size(); i++) {
                    Map<String, String> capturedBeforeSend = new LinkedHashMap<>(captured);

                    HttpRequest req = StepChainApplier.applySubstitutions(snapshots.get(i), captured);
                    HttpRequestResponse pair = HttpSender.send(api, req);
                    pairs.add(pair);

                    Set<String> referenced = StepChainer.referencedPlaceholders(snapshots.get(i).toString());
                    Map<String, String> applied = new LinkedHashMap<>();
                    for (String name : referenced) {
                        if (capturedBeforeSend.containsKey(name)) {
                            applied.put(name, capturedBeforeSend.get(name));
                        }
                    }
                    appliedPerStep.add(applied);

                    for (ExtractionRule rule : rulesPerStep.get(i)) {
                        if (!rule.isActive()) {
                            continue;
                        }
                        Optional<String> value = rule.source() == ExtractionRule.Source.REQUEST
                                ? StepChainApplier.extractFromRequest(rule.regex(), pair.request())
                                : StepChainApplier.extractFromResponse(rule.regex(), pair.response());
                        value.ifPresent(v -> captured.put(rule.parameterName(), v));
                    }
                }
                return pairs;
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }

                List<HttpRequestResponse> pairs;
                try {
                    pairs = get();
                } catch (Exception e) {
                    setBusyButtonsEnabled(true);
                    JOptionPane.showMessageDialog(MultipleRequestScanPanel.this,
                            "Failed to send requests: " + rootCauseMessage(e), "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                for (int i = 0; i < pairs.size() && i < stepPreviews.size(); i++) {
                    stepPreviews.get(i).setBaselineResponse(pairs.get(i).response());
                    stepExtractionPanels.get(i).refreshPreviews();
                    setUsedLabel(stepUsedLabels.get(i), appliedPerStep.get(i));
                }
                setBusyButtonsEnabled(true);

                if (onDone != null) {
                    try {
                        onDone.accept(pairs);
                    } catch (Exception e) {
                        JOptionPane.showMessageDialog(MultipleRequestScanPanel.this,
                                "Responses received, but fetch failed: " + rootCauseMessage(e), "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        };
        inFlightWorker = worker;
        worker.execute();
    }

    private static void setUsedLabel(JLabel label, Map<String, String> applied) {
        if (applied == null || applied.isEmpty()) {
            label.setText(" ");
            return;
        }
        String text = applied.entrySet().stream()
                .map(e -> "{{" + e.getKey() + "}} → " + truncate(e.getValue()))
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
        label.setText("Used: " + text);
    }

    private static String truncate(String value) {
        if (value == null) {
            return "";
        }
        return value.length() > 60 ? value.substring(0, 60) + "…" : value;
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
        RequestPreviewPanel lastStep = stepPreviews.get(stepPreviews.size() - 1);
        HttpResponse baselineResponse = lastStep.getBaselineResponseIfAny();
        if (baselineResponse == null) {
            JOptionPane.showMessageDialog(this, "No baseline yet. Click \"Prescan\" first to establish one.",
                    "No baseline", JOptionPane.WARNING_MESSAGE);
            return;
        }

        InjectionOptions options = currentOptions();
        long delayMillis = currentDelayMillis();

        beginScan();
        List<HttpRequest> steps = stepPreviews.stream().map(RequestPreviewPanel::getRequest).toList();
        List<List<ExtractionRule>> rulesPerStep = stepExtractionPanels.stream().map(StepExtractionRulesPanel::rules).toList();
        ScanProgressListener listener = buildListener();
        currentEngine.start(() -> MultipleRequestScanner.run(api, steps, rulesPerStep, baselineResponse, vaultManager.entries(), options,
                delayMillis, hackvertorBridge, currentEngine, listener));
    }
}
