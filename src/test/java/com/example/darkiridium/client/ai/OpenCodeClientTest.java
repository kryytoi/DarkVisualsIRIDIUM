package com.example.darkiridium.client.ai;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenCodeClientTest {
    @Test
    void recognizesCurrentDesktopCliVersionOutput() {
        assertTrue(OpenCodeClient.supportsStandalone("opencode v2.2.5\r\n"));
        assertFalse(OpenCodeClient.supportsStandalone("1.17.3\r\n"));
    }

    @Test
    void resolvesOpenCodeFreeLimitFromEventTime() {
        String event = """
                {"type":"error","timestamp":1795812412836,"error":{
                  "type":"provider.free-limit","status":429,"retryAfterMs":11587000}}
                """;
        assertEquals(Instant.ofEpochMilli(1795823999836L), OpenCodeClient.reset(event));
    }

    @Test
    void acceptsAnAbsoluteProviderResetHeader() {
        String event = """
                {"type":"error","error":{"status":429,"response":{
                  "headers":{"x-ratelimit-reset":"2026-11-27T21:00:00Z"}}}}
                """;
        assertEquals(Instant.parse("2026-11-27T21:00:00Z"), OpenCodeClient.reset(event));
    }

    @Test
    void leavesUnknownResetTimeEmpty() {
        assertNull(OpenCodeClient.reset("{\"type\":\"error\",\"error\":{\"status\":429}}"));
    }

    @Test
    void parsesAndAutoSelectsFirstAvailableNonLimitedModel() {
        var parsed = OpenCodeClient.parseModels("""
                anthropic/claude-sonnet-4-5
                google/gemini-2.5-flash-lite
                google/gemini-3.5-flash-lite
                openai/gpt-4o-mini
                """);
        assertEquals(List.of("anthropic/claude-sonnet-4-5", "google/gemini-2.5-flash-lite",
                "google/gemini-3.5-flash-lite", "openai/gpt-4o-mini"), parsed);
        assertEquals("google/gemini-3.5-flash-lite", OpenCodeClient.pickModel(parsed, Set.of()));
        assertEquals("openai/gpt-4o-mini", OpenCodeClient.pickModel(parsed, Set.of(), Set.of("google")));
        assertEquals("anthropic/claude-sonnet-4-5", OpenCodeClient.pickModel(parsed, Set.of("google/gemini-3.5-flash-lite", "openai/gpt-4o-mini")));
        assertNull(OpenCodeClient.pickModel(parsed, Set.copyOf(parsed)));
        assertEquals("", OpenCodeClient.pickModel(List.of(), Set.of()));
    }
}
