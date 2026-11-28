package dev.darkvisuals.client.ui.halloween;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Платная хэллоуинская косметика: цены и список купленных предметов.
 * Покупка и списание монет сохраняются одной транзакцией.
 */
public final class HalloweenShop {

    private static final Map<String, Integer> PRICES = new LinkedHashMap<>();

    static {
        PRICES.put("hw_bone_wings", 90);
        PRICES.put("hw_pumpkin", 100);
        PRICES.put("pet_zombie", 120);
        PRICES.put("hw_spider", 150);
        PRICES.put("pet_death", 200);
    }

    private HalloweenShop() {}

    public static boolean isHalloween(String id) {
        return PRICES.containsKey(id);
    }

    public static int price(String id) {
        return PRICES.getOrDefault(id, 0);
    }

    public static synchronized boolean isUnlocked(String id) {
        try { return HalloweenCoins.progress().unlocked(id); }
        catch (RuntimeException e) { HalloweenCoins.getCoins(); return false; }
    }

    public static synchronized boolean unlock(String id) {
        return HalloweenCoins.progress().unlock(id);
    }

    public static synchronized boolean purchase(String id) {
        return HalloweenCoins.progress().purchase(id);
    }

    static Map<String, Integer> prices() { return Map.copyOf(PRICES); }
}
