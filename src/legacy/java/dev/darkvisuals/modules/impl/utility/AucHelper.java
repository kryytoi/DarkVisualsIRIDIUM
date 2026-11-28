package dev.darkvisuals.modules.impl.utility;

import dev.darkvisuals.client.events.impl.EventHandledScreen;
import dev.darkvisuals.client.util.renderer.Render2D;
import dev.darkvisuals.client.util.renderer.fonts.Fonts;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import dev.darkvisuals.modules.settings.impl.StringSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AucHelper — подсвечивает самые дешёвые лоты в GUI аукциона (/ah).
 * Работает ТОЛЬКО на аукционе (по ключевым словам в заголовке экрана):
 * в сундуке / верстаке и прочих контейнерах не активируется.
 */
public class AucHelper extends Module {

    /** Ключевые слова в заголовке экрана, по которым определяем аукцион. */
    private final StringSetting keywords =
            new StringSetting("Ключевые слова", "аукцион, auction, аукцыон", false);

    /** Сколько самых дешёвых лотов подсвечивать. */
    private final NumberSetting topCount = new NumberSetting("Сколько подсвечивать", 1f, 1f, 5f, 1f);

    /** Показывать цену у подсвеченного лота. */
    private final BooleanSetting showPrice = new BooleanSetting("Показывать цену", true);

    /** Цена берётся из предмета в лоте или его описания. */
    private final Pattern PRICE_PATTERN = Pattern.compile("(\\d+(?:(?:[.,\\s]\\d{3})+|(?:[.,]\\d+))?)\\s*([kк]|кк)?", Pattern.CASE_INSENSITIVE);

    public AucHelper() {
        super("AucHelper", Category.Utility, "Подсвечивает самые дешёвые лоты на аукционе (/ah), только аукцион");
    }

    @EventHandler
    public void onHandledScreen(EventHandledScreen event) {
        if (!isToggled() || mc.player == null || mc.screen == null) return;
        if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) return;

        // Определяем аукцион строго по заголовку: сундуки и прочие — мимо.
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        if (!isAuctionTitle(title)) return;

        AbstractContainerMenu handler = screen.getMenu();

        // Собираем лоты с ценой: только слоты НЕ инвентаря игрока.
        List<Lot> lots = new ArrayList<>();
        for (Slot s : handler.slots) {
            if (s.container == mc.player.getInventory()) continue;
            ItemStack st = s.getItem();
            if (st.isEmpty()) continue;
            long price = parsePrice(st);
            if (price <= 0) continue;
            lots.add(new Lot(s, price));
        }
        if (lots.isEmpty()) return;

        lots.sort((a, b) -> Long.compare(a.price, b.price));

        int top = topCount.getValue().intValue();
        if (top < 1) top = 1;
        if (top > lots.size()) top = lots.size();

        Color accent = topColor();
        Color accentFill = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 34);

        for (int i = 0; i < top; i++) {
            Lot lot = lots.get(i);
            float sx = lot.slot.x + event.getGuiX();
            float sy = lot.slot.y + event.getGuiY();

            Render2D.drawRoundedRect(dev.darkvisuals.compat.GuiPose.stack(event.getDrawContext()), sx - 1, sy - 1, 18, 18, 4, accentFill);
            Render2D.drawBorder(dev.darkvisuals.compat.GuiPose.stack(event.getDrawContext()), sx - 1, sy - 1, 18, 18, 4, 0f, 1f, accent);

            if (showPrice.getValue()) {
                String label = formatPrice(lot.price) + (i == 0 ? " ⭑" : "");
                float w = Fonts.SEMIBOLD.getWidth(label, 4f) + 6;
                float hgt = Fonts.SEMIBOLD.getHeight(4f) + 4;
                float bx = sx + 8 - w / 2;
                float by = sy - hgt - 3;
                Render2D.drawRoundedRect(dev.darkvisuals.compat.GuiPose.stack(event.getDrawContext()), bx, by, w, hgt, 3, new Color(0, 0, 0, 170));
                Render2D.drawFont(dev.darkvisuals.compat.GuiPose.stack(event.getDrawContext()), Fonts.SEMIBOLD.getFont(4f),
                        label, bx + 3, by + 2, new Color(160, 255, 170));
            }
        }
    }

    private Color topColor() {
        try {
            Color c = dev.darkvisuals.client.managers.ThemeManager.getInstance().getCurrentTheme().getAccentColor();
            if (c != null) return c;
        } catch (Throwable ignored) {}
        return new Color(80, 255, 120);
    }

    private boolean isAuctionTitle(String title) {
        String raw = keywords.getValue();
        if (raw == null || raw.trim().isEmpty()) return false;
        for (String kw : raw.split(",")) {
            String k = kw.trim().toLowerCase(Locale.ROOT);
            if (!k.isEmpty() && title.contains(k)) return true;
        }
        return false;
    }

    /** Строка с ценой — сам предмет или его лор ($, "цена", "стоимость", балик). */
    private long parsePrice(ItemStack st) {
        List<String> lines = new ArrayList<>();
        lines.add(st.getHoverName().getString());
        try {
            ItemLore lore = st.get(DataComponents.LORE);
            if (lore != null) {
                for (Component t : lore.lines()) lines.add(t.getString());
            }
        } catch (Throwable ignored) {}

        for (String line : lines) {
            long p = parsePriceFrom(line);
            if (p > 0) return p;
        }
        return -1;
    }

    static final String PRICE_MARKERS = "$¥€|балик|цена|стоимость|price|cost";

    /** "1,2к" "15k" "$ 1 500" "1.500.000" — поддерживаем популярные форматы. */
    private long parsePriceFrom(String line) {
        if (line == null || line.isEmpty()) return -1;
        String low = line.toLowerCase(Locale.ROOT);
        boolean hasMarker = false;
        for (String m : PRICE_MARKERS.split("\\|")) {
            if (low.contains(m)) { hasMarker = true; break; }
        }
        if (!hasMarker) return -1;
        if (!hasDigits(low)) return -1;

        Matcher m = PRICE_PATTERN.matcher(low);
        if (!m.find()) return -1;
        try {
            String numRaw = m.group(1).replace(" ", "").replace(",", ".");
            // 1.500.000 -> 1500000 ; 1,25 -> 1.25
            if (numRaw.matches("\\d+(\\.\\d{3})+")) numRaw = numRaw.replace(".", "");
            double num = Double.parseDouble(numRaw);
            String suffix = m.group(2);
            if (suffix != null && !suffix.isEmpty()) num *= 1000;
            return (long) num;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private boolean hasDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) return true;
        }
        return false;
    }

    private static String formatPrice(long price) {
        String v = String.valueOf(price);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            sb.append(v.charAt(i));
            int rest = v.length() - 1 - i;
            if (rest > 0 && rest % 3 == 0) sb.append(' ');
        }
        return sb.toString();
    }

    private record Lot(Slot slot, long price) {}
}
