package dev.darkvisuals.client.ui.halloween;

import net.fabricmc.loader.api.FabricLoader;
import dev.darkvisuals.darkvisuals;

/**
 * Хранилище хэллоуинских коинов мини-игры.
 * Файл: &lt;gameDir&gt;/darkvisuals/halloween_progress.json (общий с магазином).
 */
public final class HalloweenCoins {

    private static final HalloweenProgress PROGRESS = new HalloweenProgress(
            FabricLoader.getInstance().getGameDir().resolve("darkvisuals"), HalloweenShop.prices());
    private static boolean errorReported;

    private HalloweenCoins() {}

    public static synchronized int getCoins() {
        try {
            return PROGRESS.coins();
        } catch (RuntimeException e) {
            if (!errorReported) darkvisuals.LOGGER.warn("[Halloween] Progress is unreadable; purchases are disabled to protect the existing save", e);
            errorReported = true;
            return 0;
        }
    }

    public static synchronized int addCoins(int amount) {
        return PROGRESS.add(amount);
    }

    /** Списывает монеты, если их достаточно. */
    public static synchronized boolean spend(int amount) {
        return PROGRESS.spend(amount);
    }

    public static synchronized void reset() {
        PROGRESS.resetCoins();
    }

    static HalloweenProgress progress() { return PROGRESS; }
}
