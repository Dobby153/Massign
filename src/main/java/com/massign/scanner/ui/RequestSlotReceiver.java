package com.massign.scanner.ui;

import burp.api.montoya.http.message.requests.HttpRequest;

public interface RequestSlotReceiver {
    void setSingleRequest(HttpRequest request);

    void setMultipleStepRequest(int stepIndex, HttpRequest request);

    int multipleStepCount();
}
