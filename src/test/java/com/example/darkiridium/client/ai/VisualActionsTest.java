package com.example.darkiridium.client.ai;

import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.ClientFeature;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VisualActionsTest {
    private static ClientFeature stub(String id) {
        return new BaseFeature(id, ClientFeature.Category.VISUALS, false) {};
    }

    @Test
    void localFallbackBuildsValidPlansForRussianAndEnglishRequests() {
        var features = List.of(stub("skeleton-esp"), stub("merry-christmas"), stub("new-year"), stub("Gazjava"), stub("Hrumki"));

        String skelPlan = VisualActions.buildFallbackPlan("включи skeleton esp", features, GuiTheme.BUILTINS);
        assertTrue(skelPlan.contains("\"op\":\"enable\""));
        assertTrue(skelPlan.contains("\"id\":\"skeleton-esp\""));
        assertTrue(skelPlan.contains("\"enabled\":true"));

        String xmasPlan = VisualActions.buildFallbackPlan("включи новогодний режим", features, GuiTheme.BUILTINS);
        assertTrue(xmasPlan.contains("\"id\":\"merry-christmas\""));
        assertTrue(xmasPlan.contains("\"id\":\"christmas\""));

        String funPlan = VisualActions.buildFallbackPlan("включи газяву и хрумки", features, GuiTheme.BUILTINS);
        assertTrue(funPlan.contains("\"id\":\"Gazjava\""));
        assertTrue(funPlan.contains("\"id\":\"Hrumki\""));

        String stylePlan = VisualActions.buildFallbackPlan("switch to liquid glass style", features, GuiTheme.BUILTINS);
        assertTrue(stylePlan.contains("\"op\":\"style\""));
        assertTrue(stylePlan.contains("LIQUID_GLASS"));
    }
}
