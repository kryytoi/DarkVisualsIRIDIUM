package com.example.darkiridium.client.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AccountStoreTest {
    @TempDir Path directory;

    @Test
    void validatesMinecraftNamesAndUsesVanillaOfflineUuid() {
        assertTrue(OfflineAccount.isValidName("Dark_123"));
        for (String invalid : new String[]{"", "ab", "abcdefghijklmnopq", "two words", "Игрок", "../player", "a\nb"}) {
            assertFalse(OfflineAccount.isValidName(invalid), invalid);
            assertThrows(IllegalArgumentException.class, () -> new OfflineAccount(invalid));
        }
        assertFalse(OfflineAccount.isValidName(null));
        assertEquals(UUID.fromString("b50ad385-829d-3141-a216-7e7d7539ba7f"), new OfflineAccount("Notch").uuid());
        assertNotEquals(new OfflineAccount("Notch").uuid(), new OfflineAccount("notch").uuid());
    }

    @Test
    void savesProfilesAndSelectionAcrossRestarts() throws IOException {
        Path file = directory.resolve("darkiridium/accounts.json");
        var state = new AccountStore.State(List.of(new OfflineAccount("Darko"), new OfflineAccount("Player_2")), "Player_2");
        new AccountStore(file).save(state);
        assertEquals(state, new AccountStore(file).load());
        String json = Files.readString(file);
        assertFalse(json.contains("token"));
        assertFalse(json.contains("password"));
        new AccountStore(file).save(new AccountStore.State(state.accounts(), null));
        assertNull(new AccountStore(file).load().selected());
        try (var files = Files.list(file.getParent())) { assertEquals(1, files.count()); }
    }

    @Test
    void ignoresInvalidAndDuplicateEntriesAndStaleSelection() throws IOException {
        Path file = directory.resolve("accounts.json");
        Files.writeString(file, """
                {"accounts":["Darko","darko","a","Player_2",null,12],"selected":"Deleted"}
                """);
        var state = new AccountStore(file).load();
        assertEquals(List.of(new OfflineAccount("Darko"), new OfflineAccount("Player_2")), state.accounts());
        assertNull(state.selected());
    }

    @Test
    void reportsCorruptFileAndPreservesItsContents() throws IOException {
        Path file = directory.resolve("accounts.json");
        Files.writeString(file, "{broken");
        assertThrows(IOException.class, () -> new AccountStore(file).load());
        assertEquals("{broken", Files.readString(file));
    }

    @Test
    void missingFileProducesEmptyState() throws IOException {
        assertEquals(new AccountStore.State(List.of(), null), new AccountStore(directory.resolve("missing.json")).load());
    }

    @Test
    void capsImportedProfiles() throws IOException {
        Path file = directory.resolve("accounts.json");
        String names = java.util.stream.IntStream.range(0, 90).mapToObj(i -> "\"Player_" + i + "\"")
                .collect(java.util.stream.Collectors.joining(","));
        Files.writeString(file, "{\"accounts\":[" + names + "]}");
        assertEquals(AccountStore.MAX_ACCOUNTS, new AccountStore(file).load().accounts().size());
    }
}
