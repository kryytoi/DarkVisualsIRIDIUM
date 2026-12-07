package com.example.darkiridium.client.ui;

/** The reference design lives inside a centered window, with world visible around it. */
public record ClickGuiLayout(int width, int height, float scale) {
    public record Rect(float x, float y, float width, float height) {
        public int ix() { return Math.round(x); }
        public int iy() { return Math.round(y); }
        public int iw() { return Math.max(1, Math.round(width)); }
        public int ih() { return Math.max(1, Math.round(height)); }
        public float right() { return x + width; }
        public float bottom() { return y + height; }
    }
    private static final float[] TAB_WIDTHS = {200,184,190,206,214,212,244};
    public static ClickGuiLayout calculate(int width, int height) {
        float panelWidth = Math.min(640, Math.min(width * .84f, height * .80f * 600 / 320));
        return new ClickGuiLayout(width,height,panelWidth/600);
    }
    public float p(float pixels) { return pixels * scale / 4; }
    public float x() { return (width-p(2400))/2; }
    public float y() { return (height-p(1280))/2; }
    public float rx(float pixels) { return x()+p(pixels); }
    public float ry(float pixels) { return y()+p(pixels); }
    public Rect panel() { return new Rect(x(),y(),p(2400),p(1280)); }
    public Rect logo() { return new Rect(rx(72),ry(40),p(72),p(72)); }
    public Rect navigation() { return new Rect(rx(520),ry(28),p(1524),p(92)); }
    public Rect tab(int index) {
        float x = navigation().x()+p(10);
        for(int previous=0;previous<index;previous++) x+=p(TAB_WIDTHS[previous]+8);
        return new Rect(x,ry(38),p(TAB_WIDTHS[index]),p(72));
    }
    public Rect close() { return new Rect(rx(2262),ry(30),p(88),p(88)); }
    public Rect settings() { return new Rect(rx(2158),ry(30),p(88),p(88)); }
    public Rect create() { return new Rect(rx(2054),ry(30),p(88),p(88)); }
    public float headerLineY() { return ry(146); }
    public Rect search() { return new Rect(rx(50),ry(188),p(2300),p(88)); }
    public float contentX() { return rx(50); }
    public float contentY() { return ry(316); }
    public float contentWidth() { return p(2300); }
    public float contentHeight() { return footerY()-p(24)-contentY(); }
    public float rowHeight() { return p(80); }
    public float rowPitch() { return p(92); }
    public int rows() { return Math.max(1,(int)((contentHeight()+p(12))/rowPitch())); }
    public float footerY() { return ry(1174); }
    public float emptyTitleY() { return ry(660); }
    public Rect cosmeticDetails() { return new Rect(rx(50),contentY(),p(1050),p(812)); }
    public Rect cosmeticPreview() { return new Rect(rx(1150),contentY(),p(1200),p(812)); }
}
