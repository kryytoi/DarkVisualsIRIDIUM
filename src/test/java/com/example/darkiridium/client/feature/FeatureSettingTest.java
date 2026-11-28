package com.example.darkiridium.client.feature;

import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FeatureSettingTest {
    @Test void numbersAreClampedAndNonFiniteInputsRejected() {
        var setting=FeatureSetting.number("scale","Scale",1,.5,2,.1);
        setting.set(new JsonPrimitive(20)); assertEquals(2,setting.number());
        assertThrows(IllegalArgumentException.class,()->setting.set(new JsonPrimitive(Double.NaN)));
        assertThrows(IllegalArgumentException.class,()->FeatureSetting.number("x","X",0,0,1,Double.NaN));
    }
    @Test void invalidChoicesDoNotOverwritePreviousValue() {
        var setting=FeatureSetting.choice("mode","Mode","Default",java.util.List.of("Default","Glass"));
        assertThrows(IllegalArgumentException.class,()->setting.set(new JsonPrimitive("Missing")));
        assertEquals("Default",setting.text()); setting.advance(-1); assertEquals("Glass",setting.text());
    }
}
