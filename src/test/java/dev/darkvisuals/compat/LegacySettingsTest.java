package dev.darkvisuals.compat;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.settings.impl.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LegacySettingsTest {
    enum PlainMode { FIRST, SECOND }
    static final class Choices extends Module {
        final BooleanSetting first=new BooleanSetting("First",true);
        final BooleanSetting second=new BooleanSetting("Second",false);
        final ListSetting list=new ListSetting("Choice",true,first,second);
        final NumberSetting conditional=new NumberSetting("Conditional",2,0,4,1,second::getValue);
        Choices() { super("Test",Category.Render); getSettings().add(list); getSettings().add(conditional); }
    }
    @Test void selectingAChoiceUpdatesTheOriginalAndClearsItsSibling() {
        var module=new Choices(); var settings=LegacySettings.adapt(module);
        assertEquals(3,settings.size());
        assertFalse(settings.get(2).isVisible());
        settings.get(1).toggle();
        assertFalse(module.first.getValue()); assertTrue(module.second.getValue());
        assertTrue(settings.get(2).isVisible());
        settings.get(0).toggle();
        assertTrue(module.first.getValue()); assertFalse(module.second.getValue());
    }
    @Test void plainEnumsCanBeRestoredWithoutNameable() {
        var setting=new EnumSetting<>("Mode",PlainMode.FIRST);
        setting.setEnumValue("SECOND"); assertEquals(PlainMode.SECOND,setting.getValue());
        assertEquals("SECOND",setting.currentEnumName());
        assertThrows(IllegalArgumentException.class,()->setting.setEnumValue("missing"));
        assertEquals(PlainMode.SECOND,setting.getValue());
    }
    enum FriendlyMode implements dev.darkvisuals.modules.settings.api.Nameable {
        FIRST("Первый"), SECOND("Второй");
        private final String name; FriendlyMode(String name){this.name=name;}
        @Override public String getName(){return name;}
    }
    static final class Named extends Module {
        final EnumSetting<FriendlyMode> mode=new EnumSetting<>("Effect",FriendlyMode.FIRST);
        Named(){super("Named",Category.Render); getSettings().add(mode);}
    }
    @Test void nameableEnumsKeepStableValuesButShowTranslatedLabels() {
        var module=new Named(); var setting=LegacySettings.adapt(module).getFirst();
        assertEquals("FIRST",setting.text());
        assertEquals(java.util.List.of("FIRST","SECOND"),setting.choices());
        assertEquals("Первый",setting.choiceLabel("FIRST"));
        setting.set(new com.google.gson.JsonPrimitive("SECOND"));
        assertEquals(FriendlyMode.SECOND,module.mode.getValue());
        assertEquals("SECOND",setting.text());
        assertEquals("Второй",setting.choiceLabel(setting.text()));
    }
    @Test void unknownEnumValuesAreStillRejected() {
        var module=new Named(); var setting=LegacySettings.adapt(module).getFirst();
        assertThrows(IllegalArgumentException.class,()->setting.set(new com.google.gson.JsonPrimitive("Unknown")));
        assertEquals(FriendlyMode.FIRST,module.mode.getValue());
    }
}
