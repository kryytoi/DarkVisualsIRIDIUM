package com.example.darkiridium.client.performance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SodiumInstallerTest {
    @Test
    void acceptsOnlySupportedContextsAndWindowsNvidiaDrivers() {
        assertFalse(SodiumInstaller.supportsRenderer(false, true, "3.3.0 NVIDIA 388.57"));
        assertFalse(SodiumInstaller.supportsRenderer(true, true, "4.6.0 NVIDIA 388.57"));
        assertFalse(SodiumInstaller.supportsRenderer(true, true, "4.6.0 NVIDIA 536.22"));
        assertTrue(SodiumInstaller.supportsRenderer(true, true, "4.6.0 NVIDIA 536.23"));
        assertTrue(SodiumInstaller.supportsRenderer(true, false, "4.6 (Core Profile) Mesa 25.0"));
    }
}
