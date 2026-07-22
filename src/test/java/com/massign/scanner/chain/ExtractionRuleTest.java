package com.massign.scanner.chain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExtractionRuleTest {

    @Test
    void activeWhenNameAndRegexBothPresent() {
        ExtractionRule rule = new ExtractionRule("sessionToken", ExtractionRule.Source.RESPONSE, "token=(\\w+)");
        assertTrue(rule.isActive());
    }

    @Test
    void inactiveWhenNameBlank() {
        ExtractionRule rule = new ExtractionRule("", ExtractionRule.Source.RESPONSE, "token=(\\w+)");
        assertFalse(rule.isActive());
    }

    @Test
    void inactiveWhenRegexBlank() {
        ExtractionRule rule = new ExtractionRule("sessionToken", ExtractionRule.Source.RESPONSE, "");
        assertFalse(rule.isActive());
    }

    @Test
    void inactiveWhenNameNull() {
        ExtractionRule rule = new ExtractionRule(null, ExtractionRule.Source.REQUEST, "token=(\\w+)");
        assertFalse(rule.isActive());
    }
}
