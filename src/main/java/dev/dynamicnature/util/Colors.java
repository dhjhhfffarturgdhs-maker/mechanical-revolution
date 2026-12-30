package dev.dynamicnature.util;

/** Colour maths on packed {@code 0xAARRGGBB} integers, the format Minecraft uses. */
public final class Colors {
    private Colors() {}

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    public static int red(int argb) {
        return argb >> 16 & 0xFF;
    }

    public static int green(int argb) {
        return argb >> 8 & 0xFF;
    }

    public static int blue(int argb) {
        return argb & 0xFF;
    }

    public static int argb(int alpha, int red, int green, int blue) {
        return channel(alpha) << 24 | channel(red) << 16 | channel(green) << 8 | channel(blue);
    }

    public static int argb(double alpha, double red, double green, double blue) {
        return argb((int) Math.round(alpha), (int) Math.round(red), (int) Math.round(green), (int) Math.round(blue));
    }

    private static int channel(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /** Blends all four channels. */
    public static int lerp(double t, int from, int to) {
        double amount = Maths.clamp01(t);
        return argb(
                Maths.lerp(amount, alpha(from), alpha(to)),
                Maths.lerp(amount, red(from), red(to)),
                Maths.lerp(amount, green(from), green(to)),
                Maths.lerp(amount, blue(from), blue(to)));
    }

    /** Blends red, green and blue but keeps the transparency of the first colour. */
    public static int lerpRgb(double t, int from, int to) {
        return lerp(t, from, to) & 0x00FFFFFF | from & 0xFF000000;
    }

    /** Makes a colour darker or brighter without touching its transparency. */
    public static int scaleRgb(int color, double factor) {
        return argb(alpha(color), red(color) * factor, green(color) * factor, blue(color) * factor);
    }

    /** How bright the colour looks to the eye, from 0 to 255. */
    public static double luminance(int color) {
        return red(color) * 0.299 + green(color) * 0.587 + blue(color) * 0.114;
    }

    /** Takes colour out of a colour: {@code amount = 1} leaves only grey. */
    public static int desaturate(int color, double amount) {
        int grey = (int) Math.round(luminance(color));
        return lerpRgb(amount, color, argb(alpha(color), grey, grey, grey));
    }
}
