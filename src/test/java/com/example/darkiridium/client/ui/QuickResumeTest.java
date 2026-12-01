package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuickResumeTest {
    @Test
    void roundTripsSavedSessionEntries() {
        var world = new QuickResume.SavedSession(QuickResume.Kind.WORLD, "My Survival World");
        var parsedWorld = QuickResume.parseSession(QuickResume.formatSession(world));
        assertEquals(world, parsedWorld);

        var server = new QuickResume.SavedSession(QuickResume.Kind.SERVER, "play.example.net:25565");
        var parsedServer = QuickResume.parseSession(QuickResume.formatSession(server));
        assertEquals(server, parsedServer);
    }

    @Test
    void rejectsInvalidSessionDataAndBlankAddresses() {
        assertNull(QuickResume.parseSession(null));
        assertNull(QuickResume.parseSession(""));
        assertNull(QuickResume.parseSession("unknown\nabc"));
        assertNull(QuickResume.parseSession("world\n   "));

        assertFalse(QuickResume.isValidServerIp(null));
        assertFalse(QuickResume.isValidServerIp("   "));
        assertTrue(QuickResume.isValidServerIp("play.example.net"));
        assertTrue(QuickResume.isValidServerIp("127.0.0.1:25565"));
    }
}
