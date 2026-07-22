package com.massign.scanner;

import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.diff.HeaderPair;
import com.massign.scanner.diff.ResponseDiffer;
import com.massign.scanner.diff.StructuredMatcher;
import com.massign.scanner.diff.Verdict;
import com.massign.scanner.inject.JsonBodyMutator;
import com.massign.scanner.inject.XmlBodyMutator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class Phase3InjectionTest {

    @Test
    void nestedJsonPathInjectsAtDeepLocationWithoutTouchingSiblings() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectAtPath(
                "{\"user\":{\"profile\":{\"name\":\"bob\"}}}", "role", "admin",
                "user.profile.role", false, false);

        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("\"role\":\"admin\""));
        assertTrue(result.mutatedBody().contains("\"name\":\"bob\""), "sibling field must be untouched");
    }

    @Test
    void nestedJsonPathSkipsWhenIntermediateMissingAndCreateMissingPathDisabled() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectAtPath(
                "{\"name\":\"bob\"}", "role", "admin", "user.profile.role", false, false);
        assertTrue(result.skipped());
    }

    @Test
    void nestedJsonPathCreatesMissingIntermediateObjectsWhenEnabled() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectAtPath(
                "{\"name\":\"bob\"}", "role", "admin", "user.profile.role", false, true);
        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("\"role\":\"admin\""));
        assertTrue(result.mutatedBody().contains("\"user\""));
    }

    @Test
    void arrayIndexPathInjectsIntoSpecificElement() {
        JsonBodyMutator.MutationResult result = JsonBodyMutator.tryInjectAtPath(
                "{\"items\":[{\"name\":\"a\"},{\"name\":\"b\"}]}", "role", "admin", "items[1].role", false, false);
        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("\"role\":\"admin\""));
    }

    @Test
    void injectAtAllLevelsProducesOneMutationPerObjectLevel() {
        List<JsonBodyMutator.LevelMutationResult> results = JsonBodyMutator.injectAtAllLevels(
                "{\"name\":\"bob\",\"nested\":{\"x\":1}}", "role", "admin", false);

        assertEquals(2, results.size(), "root + one nested object = 2 levels");
        assertTrue(results.stream().anyMatch(r -> r.levelPath().equals("(root)") && !r.result().skipped()));
        assertTrue(results.stream().anyMatch(r -> r.levelPath().equals("nested") && !r.result().skipped()));
    }

    @Test
    void xmlElementInjectionAddsChildUnderRoot() {
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(
                "<user><name>bob</name></user>", "role", "admin", null, false, false);
        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("<role>admin</role>"));
        assertTrue(result.mutatedBody().contains("<name>bob</name>"), "sibling element must be untouched");
    }

    @Test
    void xmlNestedElementPathInjectsAtDeepLocation() {
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(
                "<root><user><profile><name>bob</name></profile></user></root>",
                "role", "admin", "user.profile.role", false, false);
        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("<role>admin</role>"));
    }

    @Test
    void xmlAttributeInjectionSetsAttributeOnExistingElement() {
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(
                "<root><user id=\"1\"></user></root>", "role", "admin", "user@role", false, false);
        assertFalse(result.skipped(), "should not skip: " + result.skipReason());
        assertTrue(result.mutatedBody().contains("role=\"admin\""));
    }

    @Test
    void xmlAttributeInjectionSkipsWhenAlreadyPresentAndOverrideDisabled() {
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(
                "<root><user role=\"user\"></user></root>", "role", "admin", "user@role", false, false);
        assertTrue(result.skipped());
    }

    @Test
    void xmlParserRejectsDoctypeDeclarationsAsAnXxeHardeningGuard() {
        String maliciousXml = "<?xml version=\"1.0\"?><!DOCTYPE root [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><root>&xxe;</root>";
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(maliciousXml, "role", "admin", null, false, false);
        assertTrue(result.skipped(), "DOCTYPE-bearing XML must be rejected, not parsed");
    }

    @Test
    void structuredMatcherFindsCasingVariantOfParameterName() {
        Optional<StructuredMatcher.Match> match = StructuredMatcher.findInJson(
                "{\"name\":\"bob\",\"isAdmin\":\"true\"}", "is_admin", Optional.empty(), "true");
        assertTrue(match.isPresent());
        assertEquals("isAdmin", match.get().matchedPath());
    }

    @Test
    void structuredMatcherExcludesFieldThatAlwaysHoldsSameDefaultValue() {
        DiffResult diff = ResponseDiffer.diffBodies(
                "{\"role\":\"user\"}", List.<HeaderPair>of(),
                "{\"role\":\"user\",\"extra\":\"x\"}", List.<HeaderPair>of(),
                "role", Optional.empty(), "user");
        assertEquals(Verdict.NOT_REFLECTED, diff.verdict());
    }

    @Test
    void structuredMatchTakesPriorityAndReportsMatchedPath() {
        DiffResult diff = ResponseDiffer.diffBodies(
                "{\"user\":{\"role\":\"user\"}}", List.<HeaderPair>of(),
                "{\"user\":{\"role\":\"admin\"}}", List.<HeaderPair>of(),
                "role", Optional.of("user.role"), "admin");
        assertEquals(Verdict.CONFIRMED, diff.verdict());
        assertTrue(diff.structuredMatch());
        assertEquals("user.role", diff.matchedPath().orElseThrow());
    }

    @Test
    void substringOnlyMatchInUnstructuredResponseIsPotentialNotConfirmed() {
        DiffResult diff = ResponseDiffer.diffBodies(
                "Welcome, bob", List.<HeaderPair>of(),
                "Welcome, bob (role=admin)", List.<HeaderPair>of(),
                "role", Optional.empty(), "admin");
        assertEquals(Verdict.POTENTIAL, diff.verdict());
        assertFalse(diff.structuredMatch());
    }
}
