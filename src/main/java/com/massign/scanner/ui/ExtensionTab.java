package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.hackvertor.HackvertorBridge;
import com.massign.scanner.vault.VaultManager;

import javax.swing.*;
import java.awt.*;

public class ExtensionTab extends JPanel implements RequestSlotReceiver {

    private static final int SINGLE_TAB = 1;
    private static final int MULTIPLE_TAB = 2;

    private final JTabbedPane tabbedPane = new JTabbedPane();
    private final SingleRequestScanPanel singleRequestPanel;
    private final MultipleRequestScanPanel multipleRequestPanel;

    public ExtensionTab(MontoyaApi api, VaultManager vaultManager, HackvertorBridge hackvertorBridge) {
        setLayout(new BorderLayout());

        VaultPanel vaultPanel = new VaultPanel(api, vaultManager);
        OptionsPanel optionsPanel = new OptionsPanel();

        ResultsPanel singleRequestResults = new ResultsPanel(api);
        singleRequestPanel = new SingleRequestScanPanel(api, vaultManager, singleRequestResults, hackvertorBridge, optionsPanel);
        JSplitPane singlePage = new JSplitPane(JSplitPane.VERTICAL_SPLIT, singleRequestPanel, singleRequestResults);
        singlePage.setResizeWeight(0.6);

        ResultsPanel multipleRequestResults = new ResultsPanel(api);
        multipleRequestPanel = new MultipleRequestScanPanel(api, vaultManager, multipleRequestResults, hackvertorBridge, optionsPanel);
        JSplitPane multiplePage = new JSplitPane(JSplitPane.VERTICAL_SPLIT, multipleRequestPanel, multipleRequestResults);
        multiplePage.setResizeWeight(0.6);

        tabbedPane.addTab("Vault", vaultPanel);
        tabbedPane.addTab("Single", singlePage);
        tabbedPane.addTab("Multiple", multiplePage);
        tabbedPane.addTab("Options", optionsPanel);

        add(tabbedPane, BorderLayout.CENTER);
    }

    public RequestSlotReceiver requestSlotReceiver() {
        return this;
    }

    @Override
    public void setSingleRequest(HttpRequest request) {
        singleRequestPanel.setSingleRequest(request);
        SwingUtilities.invokeLater(() -> tabbedPane.setSelectedIndex(SINGLE_TAB));
    }

    @Override
    public void setMultipleStepRequest(int stepIndex, HttpRequest request) {
        multipleRequestPanel.setMultipleStepRequest(stepIndex, request);
        SwingUtilities.invokeLater(() -> tabbedPane.setSelectedIndex(MULTIPLE_TAB));
    }

    @Override
    public int multipleStepCount() {
        return multipleRequestPanel.multipleStepCount();
    }
}
