package com.massign.scanner;

import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.diff.HeaderPair;
import com.massign.scanner.diff.ResponseDiffer;
import com.massign.scanner.diff.Verdict;
import com.massign.scanner.inject.JsonBodyMutator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TwoRequestVerificationTest {

    private static Process vulnerableApp;
    private static Process patchedApp;
    private static final int VULNERABLE_PORT = 58422;
    private static final int PATCHED_PORT = 58423;
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @BeforeAll
    static void startApps() throws Exception {
        String python = System.getenv().getOrDefault("PYTHON3", "python3");

        vulnerableApp = startApp(python, VULNERABLE_PORT, false);
        patchedApp = startApp(python, PATCHED_PORT, true);

        waitUntilUp(VULNERABLE_PORT);
        waitUntilUp(PATCHED_PORT);
    }

    private static Process startApp(String python, int port, boolean patched) throws IOException {
        ProcessBuilder pb = patched
                ? new ProcessBuilder(python, "testapp/vulnerable_app.py", String.valueOf(port), "--patched")
                : new ProcessBuilder(python, "testapp/vulnerable_app.py", String.valueOf(port));
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        return pb.start();
    }

    @AfterAll
    static void stopApps() {
        if (vulnerableApp != null) vulnerableApp.destroy();
        if (patchedApp != null) patchedApp.destroy();
    }

    private static void waitUntilUp(int port) throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            try {
                CLIENT.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/profile")).GET().build(),
                        HttpResponse.BodyHandlers.discarding());
                return;
            } catch (IOException e) {
                Thread.sleep(100);
            }
        }
        fail("Toy app did not start on port " + port);
    }

    private static String put(int port, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/profile"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return CLIENT.send(req, HttpResponse.BodyHandlers.ofString()).body();
    }

    private static String get(int port) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/profile"))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        return CLIENT.send(req, HttpResponse.BodyHandlers.ofString()).body();
    }

    private static DiffResult runTwoRequestSequence(int port, String armBody, String parameterName, String value) throws Exception {
        put(port, armBody);
        String baselineB = get(port);

        JsonBodyMutator.MutationResult mutation = JsonBodyMutator.tryInjectTopLevel(armBody, parameterName, value, false);
        assertFalse(mutation.skipped(), "injection should not be skipped: " + mutation.skipReason());

        put(port, mutation.mutatedBody());
        String verifyB = get(port);

        return ResponseDiffer.diffBodies(baselineB, List.<HeaderPair>of(), verifyB, List.<HeaderPair>of(),
                parameterName, Optional.empty(), value);
    }

    @Test
    void vulnerableAppYieldsConfirmedVerdictViaIndependentReadBack() throws Exception {
        DiffResult diff = runTwoRequestSequence(VULNERABLE_PORT, "{\"name\":\"alice\"}", "role", "admin");
        assertEquals(Verdict.CONFIRMED, diff.verdict());
    }

    @Test
    void patchedAppYieldsNotReflectedTrueNegative() throws Exception {
        DiffResult diff = runTwoRequestSequence(PATCHED_PORT, "{\"name\":\"alice\"}", "role", "admin");
        assertEquals(Verdict.NOT_REFLECTED, diff.verdict());
    }

    @Test
    void mutateResponseAloneRevealsNothingBecausePutDoesNotEcho() throws Exception {
        String putResponseBody = put(VULNERABLE_PORT, "{\"name\":\"carol\",\"role\":\"admin\"}");
        assertTrue(putResponseBody.isEmpty(), "PUT /profile must not echo the body (that's the whole point of Mode 2)");
    }
}
