package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.ui.editor.EditorOptions;
import burp.api.montoya.ui.editor.HttpRequestEditor;
import burp.api.montoya.ui.editor.HttpResponseEditor;

import javax.swing.*;
import java.awt.*;

public class RequestPreviewPanel extends JPanel {

    private final String roleLabel;
    private final JLabel headerLabel;
    private final HttpRequestEditor requestEditor;
    private final HttpResponseEditor responseEditor;
    private boolean hasRequest = false;
    private HttpResponse baselineResponse;

    private HttpRequest cachedRequest;

    public RequestPreviewPanel(MontoyaApi api, String roleLabel) {
        this.roleLabel = roleLabel;
        setLayout(new BorderLayout(2, 2));
        headerLabel = new JLabel(emptyStateText());
        headerLabel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        requestEditor = api.userInterface().createHttpRequestEditor();
        responseEditor = api.userInterface().createHttpResponseEditor(EditorOptions.READ_ONLY);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, requestEditor.uiComponent(), responseEditor.uiComponent());
        split.setResizeWeight(0.5);

        add(headerLabel, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        setPreferredSize(new Dimension(100, 600));
    }

    private String emptyStateText() {
        return roleLabel + ": (no request set — right-click a request and choose \"Send to Massign\")";
    }

    public void setRequest(HttpRequest request) {
        headerLabel.setText(roleLabel);
        requestEditor.setRequest(request);
        cachedRequest = request;
        responseEditor.setResponse(HttpResponse.httpResponse());
        baselineResponse = null;
        hasRequest = true;
    }

    public void setBaselineResponse(HttpResponse response) {
        if (response != null) {
            responseEditor.setResponse(response);
            baselineResponse = response;
        }
    }

    public boolean hasRequest() {
        return hasRequest;
    }

    public HttpRequest getRequest() {
        if (requestEditor.isModified()) {
            HttpRequest edited = requestEditor.getRequest();
            cachedRequest = edited.withBody(edited.body());
        }
        return cachedRequest;
    }

    public HttpResponse getBaselineResponseIfAny() {
        return baselineResponse;
    }
}
