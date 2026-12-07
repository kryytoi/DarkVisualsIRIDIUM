package com.example.darkiridium.client.feature;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Objects;

/** Typed settings shared by the HUD, migrated modules and their configuration screens. */
public final class FeatureSetting {
    public enum Kind { BOOLEAN, NUMBER, KEY, CHOICE, COLOR, TEXT, ACTION }
    private final String id, label;
    private final Kind kind;
    private final List<String> choices;
    private final double minimum, maximum, step;
    private final JsonElement defaultValue;
    private final Runnable action;
    private JsonElement value;
    private boolean hidden;
    private java.util.function.BooleanSupplier visible=()->true;
    private java.util.function.Supplier<JsonElement> externalRead;
    private java.util.function.Consumer<JsonElement> externalWrite;
    private java.util.function.Function<String,String> choiceLabels=java.util.function.Function.identity();

    private FeatureSetting(String id, String label, Kind kind, JsonElement initial,
                           List<String> choices, double min, double max, double step, Runnable action) {
        if (id == null || !id.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,63}")) throw new IllegalArgumentException("Invalid setting id");
        this.id=id; this.label=Objects.requireNonNull(label); this.kind=kind;
        this.choices=List.copyOf(choices); this.minimum=min; this.maximum=max; this.step=step; this.action=action;
        this.defaultValue=initial.deepCopy(); this.value=initial.deepCopy();
    }
    public static FeatureSetting bool(String id,String label,boolean value) {
        return new FeatureSetting(id,label,Kind.BOOLEAN,new JsonPrimitive(value),List.of(),0,1,1,null);
    }
    public static FeatureSetting number(String id,String label,double value,double min,double max,double step) {
        if (!Double.isFinite(value) || !Double.isFinite(min) || !Double.isFinite(max) || !Double.isFinite(step) || min>max || step<=0)
            throw new IllegalArgumentException("Invalid number setting");
        return new FeatureSetting(id,label,Kind.NUMBER,new JsonPrimitive(Math.clamp(value,min,max)),List.of(),min,max,step,null);
    }
    public static FeatureSetting choice(String id,String label,String value,List<String> choices) {
        if (choices.isEmpty() || !choices.contains(value)) throw new IllegalArgumentException("Invalid choice");
        return new FeatureSetting(id,label,Kind.CHOICE,new JsonPrimitive(value),choices,0,0,0,null);
    }
    public static FeatureSetting color(String id,String label,int value) {
        return new FeatureSetting(id,label,Kind.COLOR,new JsonPrimitive(value),List.of(),0,0,0,null);
    }
    public static FeatureSetting key(String id,String label,int value) {
        if(value < -1 || value>348) throw new IllegalArgumentException("Invalid key");
        return new FeatureSetting(id,label,Kind.KEY,new JsonPrimitive(value),List.of(),-1,348,1,null);
    }
    public static FeatureSetting text(String id,String label,String value) {
        return new FeatureSetting(id,label,Kind.TEXT,new JsonPrimitive(value),List.of(),0,0,0,null);
    }
    public static FeatureSetting action(String id,String label,Runnable action) {
        return new FeatureSetting(id,label,Kind.ACTION,new JsonPrimitive(false),List.of(),0,0,0,Objects.requireNonNull(action));
    }
    public String id() { return id; }
    public String label() { return label; }
    public Kind kind() { return kind; }
    public FeatureSetting hidden() { hidden=true; return this; }
    public boolean isHidden() { return hidden; }
    public boolean isVisible() { return !hidden && visible.getAsBoolean(); }
    public FeatureSetting visibleWhen(java.util.function.BooleanSupplier predicate) { visible=Objects.requireNonNull(predicate); return this; }
    public FeatureSetting bind(java.util.function.Supplier<JsonElement> read,java.util.function.Consumer<JsonElement> write) {
        externalRead=read; externalWrite=write; return this;
    }
    /** Display-only translation for stable choice values, resolved each frame after resources load. */
    public FeatureSetting choiceLabels(java.util.function.Function<String,String> labels) {
        choiceLabels=java.util.Objects.requireNonNull(labels); return this;
    }
    public String choiceLabel(String value) { return choiceLabels.apply(value); }
    public List<String> choices() { return choices; }
    public double minimum() { return minimum; }
    public double maximum() { return maximum; }
    public double step() { return step; }
    public JsonElement json() { return (externalRead==null?value:externalRead.get()).deepCopy(); }
    public boolean bool() { return json().getAsBoolean(); }
    public double number() { return json().getAsDouble(); }
    public int color() { return json().getAsInt(); }
    public String text() { return json().getAsString(); }
    public void invoke() { if (action != null) action.run(); }
    public void reset() { set(defaultValue); }
    public void set(JsonElement input) {
        if (kind==Kind.ACTION) return;
        if (input==null || !input.isJsonPrimitive()) throw new IllegalArgumentException("Invalid setting value");
        var primitive=input.getAsJsonPrimitive();
        switch(kind) {
            case BOOLEAN -> { if (!primitive.isBoolean()) throw new IllegalArgumentException("Expected boolean"); }
            case NUMBER -> {
                if (!primitive.isNumber() || !Double.isFinite(input.getAsDouble())) throw new IllegalArgumentException("Expected finite number");
                input=new JsonPrimitive(Math.clamp(input.getAsDouble(),minimum,maximum));
            }
            case KEY -> {
                if(!primitive.isNumber() || input.getAsDouble()!=input.getAsInt() || input.getAsInt() < -1 || input.getAsInt()>348)
                    throw new IllegalArgumentException("Expected keyboard code");
            }
            case COLOR -> {
                if (!primitive.isNumber() || input.getAsDouble()!=input.getAsInt()) throw new IllegalArgumentException("Expected ARGB integer");
                input=new JsonPrimitive(input.getAsInt());
            }
            case CHOICE -> {
                if (!primitive.isString() || !choices.contains(input.getAsString())) throw new IllegalArgumentException("Unknown choice");
            }
            case TEXT -> { if (!primitive.isString() || input.getAsString().length()>2048) throw new IllegalArgumentException("Invalid text"); }
            default -> { }
        }
        if(externalWrite!=null) externalWrite.accept(input.deepCopy());
        value=input.deepCopy();
    }
    public void toggle() { set(new JsonPrimitive(!bool())); }
    public void advance(int direction) {
        if(kind==Kind.CHOICE) set(new JsonPrimitive(choices.get(Math.floorMod(choices.indexOf(text())+direction,choices.size()))));
        if(kind==Kind.NUMBER) set(new JsonPrimitive(number()+direction*step));
    }
}
