package com.massign.scanner;

import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.diff.HeaderPair;
import com.massign.scanner.diff.ResponseDiffer;
import com.massign.scanner.diff.Verdict;
import com.massign.scanner.inject.JsonBodyMutator;
import com.massign.scanner.vault.PathSyntax;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultJsonSchema;
import com.massign.scanner.vault.VaultSource;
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

class EndToEndVerificationTest {

    private static Process appProcess;
    private static final int PORT = 58421;
    private static final String BASE_URL = "http://127.0.0.1:" + PORT;
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @BeforeAll
    static void startApp() throws Exception {
        String python = System.getenv().getOrDefault("PYTHON3", "python3");
        ProcessBuilder pb = new ProcessBuilder(python, "testapp/vulnerable_app.py", String.valueOf(PORT));
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        appProcess = pb.start();
        waitUntilUp();
    }

    @AfterAll
    static void stopApp() {
        if (appProcess != null) {
            appProcess.destroy();
        }
    }

    private static void waitUntilUp() throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            try {
                CLIENT.send(java.net.http.HttpRequest.newBuilder(URI.create(BASE_URL + "/users/999999")).GET().build(),
                        java.net.http.HttpResponse.BodyHandlers.discarding());
                return;
            } catch (IOException e) {
                Thread.sleep(100);
            }
        }
        fail("Toy vulnerable app did not start on port " + PORT);
    }

    private record Resp(int status, String body) {
    }

    private static Resp post(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        return new Resp(resp.statusCode(), resp.body());
    }

    @Test
    void massAssignmentIsFlaggedAsConfirmedViaStructuredMatch() throws Exception {
        Resp baseline = post("/users", "{\"name\":\"bob\"}");
        assertEquals(201, baseline.status());
        assertTrue(baseline.body().contains("\"role\": \"user\""), "baseline should get the default role");

        JsonBodyMutator.MutationResult mutation = JsonBodyMutator.tryInjectTopLevel(
                "{\"name\":\"bob\"}", "role", "admin", false);
        assertFalse(mutation.skipped(), "injection should not be skipped: " + mutation.skipReason());
        assertTrue(mutation.mutatedBody().contains("\"role\":\"admin\""));

        Resp mutated = post("/users", mutation.mutatedBody());
        assertEquals(201, mutated.status());
        assertTrue(mutated.body().contains("\"role\": \"admin\""), "vulnerable app should mass-assign the injected role");

        DiffResult diff = ResponseDiffer.diffBodies(
                baseline.body(), List.<HeaderPair>of(),
                mutated.body(), List.<HeaderPair>of(),
                "role", Optional.empty(), "admin");

        assertEquals(Verdict.CONFIRMED, diff.verdict());
        assertTrue(diff.structuredMatch());
        assertTrue(diff.matchedLocation().isPresent());
        assertEquals("BODY", diff.matchedLocation().get());
    }

    @Test
    void addOnlyInjectionSkipsWhenParameterAlreadyPresentAndOverrideDisabled() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectTopLevel(
                "{\"name\":\"bob\",\"role\":\"superadmin\"}", "role", "admin", false);
        assertTrue(result.skipped());
    }

    @Test
    void overrideExistingReplacesThePresentValue() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectTopLevel(
                "{\"name\":\"bob\",\"role\":\"superadmin\"}", "role", "admin", true);
        assertFalse(result.skipped());
        assertTrue(result.mutatedBody().contains("\"role\":\"admin\""));
    }

    @Test
    void valueTypeCoercionParsesBooleansAndNumbersAsJsonTypes() {
        JsonBodyMutator.MutationResult boolResult = JsonBodyMutator.tryInjectTopLevel(
                "{\"name\":\"bob\"}", "isAdmin", "true", false);
        assertFalse(boolResult.skipped());
        assertTrue(boolResult.mutatedBody().contains("\"isAdmin\":true"), "should inject a real boolean, not the string \"true\"");

        JsonBodyMutator.MutationResult plainStringResult = JsonBodyMutator.tryInjectTopLevel(
                "{\"name\":\"bob\"}", "role", "admin", false);
        assertFalse(plainStringResult.skipped());
        assertTrue(plainStringResult.mutatedBody().contains("\"role\":\"admin\""), "plain non-JSON string should fall back to a text node");
    }

    @Test
    void diffExcludesValuesAlreadyPresentInBaselineAsFalsePositiveGuard() {
        DiffResult diff = ResponseDiffer.diffBodies(
                "{\"name\":\"bob\",\"role\":\"user\"}", List.of(),
                "{\"name\":\"eve\",\"role\":\"user\"}", List.of(),
                "role", Optional.empty(), "user");
        assertEquals(Verdict.NOT_REFLECTED, diff.verdict());
    }

    @Test
    void diffFlagsCleanReflectionAsNotReflectedWhenValueMissingEntirely() {
        DiffResult diff = ResponseDiffer.diffBodies(
                "{\"name\":\"bob\"}", List.of(),
                "{\"name\":\"bob\"}", List.of(),
                "role", Optional.empty(), "admin");
        assertEquals(Verdict.NOT_REFLECTED, diff.verdict());
    }

    @Test
    void vaultJsonSchemaParsesValidEntriesAndWarnsOnMalformedOnes() {
        String json = """
                [
                  { "parameter": "role", "value": "admin" },
                  { "parameter": "role", "value": "admin", "path": "user.profile.role" },
                  { "value": "missing-parameter-name" },
                  { "parameter": "isAdmin", "value": true }
                ]
                """;
        VaultJsonSchema.ImportResult result = VaultJsonSchema.parse(json);

        assertEquals(3, result.entries().size());
        assertEquals(1, result.warnings().size());

        VaultEntry first = result.entries().get(0);
        assertEquals("role", first.parameterName());
        assertEquals("admin", first.value());
        assertTrue(first.path().isEmpty());
        assertEquals(VaultSource.MANUAL_JSON, first.source());

        VaultEntry second = result.entries().get(1);
        assertEquals("user.profile.role", second.path().orElseThrow());
        assertEquals(PathSyntax.JSON_DOTTED, second.pathSyntax());

        VaultEntry fourth = result.entries().get(2);
        assertEquals("true", fourth.value(), "boolean JSON literal should be coerced to its text form");
    }
}
