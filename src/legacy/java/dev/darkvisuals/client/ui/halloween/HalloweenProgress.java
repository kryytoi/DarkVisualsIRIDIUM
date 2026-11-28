package dev.darkvisuals.client.ui.halloween;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A single atomic save for both coins and purchases; old saves are migrated without deleting them. */
final class HalloweenProgress {
    private final Path directory;
    private final Map<String, Integer> prices;
    private int coins;
    private Set<String> unlocked = new HashSet<>();
    private boolean loaded;
    private RuntimeException loadFailure;

    HalloweenProgress(Path directory, Map<String, Integer> prices) {
        this.directory = directory;
        this.prices = Map.copyOf(prices);
    }

    synchronized int coins() { load(); return coins; }
    synchronized boolean unlocked(String id) { load(); return unlocked.contains(id); }

    synchronized int add(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Coin rewards cannot be negative");
        load();
        int next = (int) Math.min(Integer.MAX_VALUE, (long) coins + amount);
        if (next != coins) commit(next, unlocked);
        return coins;
    }

    synchronized boolean spend(int amount) {
        if (amount < 0) return false;
        load();
        if (coins < amount) return false;
        if (amount > 0) commit(coins - amount, unlocked);
        return true;
    }

    synchronized boolean purchase(String id) {
        load();
        Integer price = prices.get(id);
        if (price == null) return false;
        if (unlocked.contains(id)) return true;
        if (coins < price) return false;
        Set<String> next = new HashSet<>(unlocked);
        next.add(id);
        commit(coins - price, next);
        return true;
    }

    synchronized boolean unlock(String id) {
        load();
        if (!prices.containsKey(id) || unlocked.contains(id)) return false;
        Set<String> next = new HashSet<>(unlocked);
        next.add(id);
        commit(coins, next);
        return true;
    }

    synchronized void resetCoins() { load(); commit(0, unlocked); }

    private void load() {
        if (loaded) return;
        if (loadFailure != null) throw loadFailure;
        Path file = directory.resolve("halloween_progress.json");
        try {
            JsonObject wallet;
            JsonObject shop;
            if (Files.isRegularFile(file)) {
                wallet = shop = read(file);
            } else {
                wallet = read(directory.resolve("halloween_coins.json"));
                shop = read(directory.resolve("halloween_shop.json"));
            }
            int balance = 0;
            if (wallet.has("coins")) balance = (int) Math.max(0, Math.min(Integer.MAX_VALUE, wallet.get("coins").getAsLong()));
            Set<String> purchases = new HashSet<>();
            if (shop.has("unlocked")) {
                for (JsonElement element : shop.getAsJsonArray("unlocked")) {
                    String id = element.getAsString();
                    if (prices.containsKey(id)) purchases.add(id);
                }
            }
            coins = balance;
            unlocked = purchases;
            loaded = true;
        } catch (IOException e) {
            loadFailure = new UncheckedIOException("Cannot read Halloween progress; the existing save was not overwritten", e);
            throw loadFailure;
        } catch (RuntimeException e) {
            loadFailure = new IllegalStateException("Invalid Halloween progress; the existing save was not overwritten", e);
            throw loadFailure;
        }
    }

    private static JsonObject read(Path file) throws IOException {
        return Files.isRegularFile(file)
                ? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject()
                : new JsonObject();
    }

    private void commit(int balance, Set<String> purchases) {
        Path temp = null;
        try {
            Files.createDirectories(directory);
            JsonObject object = new JsonObject();
            object.addProperty("version", 1);
            object.addProperty("coins", balance);
            JsonArray array = new JsonArray();
            purchases.stream().sorted().forEach(array::add);
            object.add("unlocked", array);
            temp = Files.createTempFile(directory, ".halloween-", ".tmp");
            Files.writeString(temp, object.toString(), StandardCharsets.UTF_8);
            Path file = directory.resolve("halloween_progress.json");
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            coins = balance;
            unlocked = new HashSet<>(purchases);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save Halloween progress", e);
        } finally {
            if (temp != null) {
                try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
            }
        }
    }
}
