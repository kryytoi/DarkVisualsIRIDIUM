package com.example.darkiridium.client.ai;

import java.time.Instant;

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
}
