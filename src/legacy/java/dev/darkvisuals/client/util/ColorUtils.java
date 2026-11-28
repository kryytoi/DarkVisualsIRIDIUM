package dev.darkvisuals.client.util;

import dev.darkvisuals.darkvisuals;
import lombok.experimental.UtilityClass;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.nio.ByteBuffer;

@UtilityClass
public class ColorUtils implements Wrapper {

    public Color picker(float x, float y) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(4);

        GL11.glReadPixels(
                (int) (x * mc.getWindow().getGuiScale()),
                (int) ((mc.getWindow().getGuiScaledHeight() - y) * mc.getWindow().getGuiScale()),
                1, 1,
                GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, buffer
        );

        return new Color(buffer.get() & 0xFF, buffer.get() & 0xFF, buffer.get() & 0xFF);
    }

    public Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public Color fade(Color color1, Color color2, float alpha) {
        int r = (int) (color1.getRed() * (1 - alpha) + color2.getRed() * alpha);
        int g = (int) (color1.getGreen() * (1 - alpha) + color2.getGreen() * alpha);
        int b = (int) (color1.getBlue() * (1 - alpha) + color2.getBlue() * alpha);
        int a = (int) (color1.getAlpha() * (1 - alpha) + color2.getAlpha() * alpha);

        return new Color(r, g, b, a);
    }

    public Color pulse(Color color, long speed) {
        speed = Mth.clamp(speed, 0, 30);

        double sin = Math.sin(Math.TAU * (speed / 30f) * ((System.currentTimeMillis() - darkvisuals.getInstance().getInitTime()) / 1000f));
        double scale = (sin + 1f) / 2f;
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (color.getAlpha() * scale));
    }

    public Color offset(Color color, float alpha) {
        alpha = Mth.clamp(alpha, 0, 1);
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (color.getAlpha() * alpha));
    }

    public Color getGlobalColor(int alpha) {
        return new Color(68, 91, 150, alpha);
    }

    public Color getGlobalColor() {
        return getGlobalColor(255);
    }

    public Color gradient(Color color1, Color color2, float amount) {
        amount = Mth.clamp(amount, 0, 1);
        int r = Mth.lerpInt(amount, color1.getRed(), color2.getRed());
        int g = Mth.lerpInt(amount, color1.getGreen(), color2.getGreen());
        int b = Mth.lerpInt(amount, color1.getBlue(), color2.getBlue());
        int a = Mth.lerpInt(amount, color1.getAlpha(), color2.getAlpha());

        return new Color(r, g, b, a);
    }

    public static int rgb(int r, int g, int b) {
        return new Color(r, g, b).getRGB();
    }

    public static int getRed(int rgb) {
        return (rgb >> 16) & 0xFF;
    }

    public static int getGreen(int rgb) {
        return (rgb >> 8) & 0xFF;
    }

    public static int getBlue(int rgb) {
        return rgb & 0xFF;
    }

    public static int getAlpha(int rgba) {
        return (rgba >> 24) & 0xFF;
    }
}
