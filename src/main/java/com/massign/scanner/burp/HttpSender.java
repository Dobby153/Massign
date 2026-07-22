package com.massign.scanner.burp;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;

public final class HttpSender {

    private HttpSender() {
    }

    public static HttpRequestResponse send(MontoyaApi api, HttpRequest request) throws Exception {
        try {
            return api.http().sendRequest(request);
        } catch (Exception firstAttemptFailure) {
            try {
                return api.http().sendRequest(request);
            } catch (Exception secondAttemptFailure) {
                secondAttemptFailure.addSuppressed(firstAttemptFailure);
                throw secondAttemptFailure;
            }
        }
    }
}
