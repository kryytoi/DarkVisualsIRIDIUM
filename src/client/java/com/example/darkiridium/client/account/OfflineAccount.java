package com.example.darkiridium.client.account;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

public record OfflineAccount(String name) {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    public OfflineAccount {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Nickname must contain 3–16 Latin letters, digits or underscores");
        }
    }

    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public UUID uuid() {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }
}
