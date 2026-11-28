package com.example.darkiridium.client.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Only public nicknames are stored; launcher credentials never enter this file. */
public final class AccountStore {
    public static final int MAX_ACCOUNTS = 64;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;

    public AccountStore(Path file) {
        this.file = file;
    }

    public State load() throws IOException {
        if (!Files.exists(file)) {
            return new State(List.of(), null);
        }
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            List<OfflineAccount> accounts = new ArrayList<>();
            if (root.has("accounts")) {
                for (JsonElement value : root.getAsJsonArray("accounts")) {
                    if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) continue;
                    String name = value.getAsString();
                    if (OfflineAccount.isValidName(name)
                            && accounts.stream().noneMatch(account -> account.name().equalsIgnoreCase(name))
                            && accounts.size() < MAX_ACCOUNTS) {
                        accounts.add(new OfflineAccount(name));
                    }
                }
            }
            String selected = root.has("selected") && !root.get("selected").isJsonNull()
                    ? root.get("selected").getAsString() : null;
            boolean exists = false;
            for (OfflineAccount account : accounts) {
                if (account.name().equals(selected)) exists = true;
            }
            return new State(accounts, exists ? selected : null);
        } catch (RuntimeException exception) {
            throw new IOException("Invalid Dark Iridium account file", exception);
        }
    }

    public void save(State state) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        JsonArray names = new JsonArray();
        state.accounts().forEach(account -> names.add(account.name()));
        root.add("accounts", names);
        root.addProperty("selected", state.selected());
        Path temporary = Files.createTempFile(file.toAbsolutePath().getParent(), "accounts-", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public record State(List<OfflineAccount> accounts, String selected) {
        public State {
            accounts = List.copyOf(accounts);
        }
    }
}
