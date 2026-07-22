package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.ui.editor.EditorOptions;
import burp.api.montoya.ui.editor.HttpRequestEditor;
import burp.api.montoya.ui.editor.HttpResponseEditor;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class RequestResponseDetailPanel extends JPanel {

    private final MontoyaApi api;
    private final JTabbedPane tabs = new JTabbedPane();
    private final List<Slot> slots = new ArrayList<>();

    public RequestResponseDetailPanel(MontoyaApi api) {
        this.api = api;
        setLayout(new BorderLayout());
        add(tabs, BorderLayout.CENTER);
    }

    public void clear() {
        tabs.removeAll();
        slots.clear();
    }

    public void show(HttpRequestResponse mutatedPair, List<HttpRequestResponse> intermediatePairs, HttpRequestResponse verifyPair) {
        tabs.removeAll();
        slots.clear();

        addTab("Mutated", mutatedPair);
        int stepNumber = 2;
        if (intermediatePairs != null) {
            for (HttpRequestResponse pair : intermediatePairs) {
                addTab("Step " + stepNumber, pair);
                stepNumber++;
            }
        }
        if (verifyPair != null) {
            addTab("Verify", verifyPair);
        }

        if (tabs.getTabCount() > 0) {
            tabs.setSelectedIndex(tabs.getTabCount() - 1);
        }
    }

    private void addTab(String title, HttpRequestResponse pair) {
        Slot slot = new Slot(api);
        slot.set(pair);
        slots.add(slot);
        tabs.addTab(title, slot.component());
    }

    private static final class Slot {
        private final HttpRequestEditor requestEditor;
        private final HttpResponseEditor responseEditor;
        private final JSplitPane split;

        Slot(MontoyaApi api) {
            requestEditor = api.userInterface().createHttpRequestEditor(EditorOptions.READ_ONLY);
            responseEditor = api.userInterface().createHttpResponseEditor(EditorOptions.READ_ONLY);
            split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, requestEditor.uiComponent(), responseEditor.uiComponent());
            split.setResizeWeight(0.5);
        }

        Component component() {
            return split;
        }

        void set(HttpRequestResponse pair) {
            if (pair == null) {
                clear();
                return;
            }
            requestEditor.setRequest(pair.request());
            if (pair.response() != null) {
                responseEditor.setResponse(pair.response());
            }
        }

        void clear() {
            requestEditor.setRequest(burp.api.montoya.http.message.requests.HttpRequest.httpRequest());
            responseEditor.setResponse(burp.api.montoya.http.message.responses.HttpResponse.httpResponse());
        }
    }
}
