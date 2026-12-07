package wtf.uitems.client.renderer.imgui;

import imgui.ImDrawList;
import wtf.uitems.utility.render.ColorUtility;

public final class Text {
    public static final int LEFT = 1;
    public static final int CENTER = 2;
    public static final int RIGHT = 4;
    public static final int TOP = 8;
    public static final int MIDDLE = 16;
    public static final int BOTTOM = 32;
    public static final int BASELINE = 64;

    private static final float CLIP = 1.0E7F;
    private static final char CODE = '§';
    private static final int[] COLORS = new int[16];
    private static final String CODES = "0123456789abcdef";

    static {
        for (int i = 0; i < 16; i++) {
            int bright = (i >> 3 & 1) * 85;
            int red = (i >> 2 & 1) * 170 + bright;
            int green = (i >> 1 & 1) * 170 + bright;
            int blue = (i & 1) * 170 + bright;
            if (i == 6) red += 85;
            COLORS[i] = red << 16 | green << 8 | blue;
        }
    }

    private Text() {
    }

    public static float draw(ImDrawList draw, Font font, String text, float x, float y, float size, int argb) {
        return draw(draw, font, text, x, y, size, argb, LEFT | BASELINE);
    }

    public static float shadow(ImDrawList draw, Font font, String text, float x, float y, float size, int argb) {
        render(draw, font, text, x + 0.5F, y + 0.5F, size, shade(argb), LEFT | BASELINE, true);
        return draw(draw, font, text, x, y, size, argb, LEFT | BASELINE);
    }

    public static float draw(ImDrawList draw, Font font, String text, float x, float y, float size, int argb, int align) {
        return render(draw, font, text, x, y, size, argb, align, false);
    }

    public static float gradient(ImDrawList draw, Font font, String text, float x, float y, float size, int from, int to, boolean shadow) {
        float at = x;
        for (int i = 0; i < text.length(); i++) {
            String glyph = String.valueOf(text.charAt(i));
            int color = ColorUtility.interpolateColorsBackAndForth(10, i * 15, from, to);
            if (shadow) shadow(draw, font, glyph, at, y, size, color);
            else draw(draw, font, glyph, at, y, size, color);
            at += width(font, glyph, size);
        }
        return at;
    }

    public static void ghost(ImDrawList draw, Font font, String text, float x, float y, float size, int from, int to, float offsetX, float offsetY) {
        float at = x;
        for (int i = 0; i < text.length(); i++) {
            String glyph = String.valueOf(text.charAt(i));
            int color = ColorUtility.interpolateColorsBackAndForth(10, i * 15, from, to);
            for (int step = 1; step <= 3; step++) {
                float ratio = step / 3.0F;
                draw(draw, font, glyph, at + offsetX * ratio, y + offsetY + offsetY * ratio, size,
                        ColorUtility.applyOpacity(color, (int) (160 * (1.0F - ratio * 0.7F))));
            }
            draw(draw, font, glyph, at, y, size, color);
            at += width(font, glyph, size);
        }
    }

    public static String trim(Font font, String text, float maxWidth, float size) {
        StringBuilder out = new StringBuilder();
        float used = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == CODE) {
                out.append(c);
                if (i + 1 < text.length()) out.append(text.charAt(++i));
                continue;
            }
            used += width(font, String.valueOf(c), size);
            if (used > maxWidth) break;
            out.append(c);
        }
        return out.toString();
    }

    public static float width(Font font, String text, float size) {
        if (text.isEmpty() || !ImGuiManager.ready()) return 0;
        float scale = ImGuiManager.guiScale();
        float pixels = pixels(size, scale);
        if (pixels < 1) return 0;
        return measure(font, text.indexOf(CODE) < 0 ? text : strip(text), pixels) / scale;
    }

    public static float height(Font font, float size) {
        return (font.ascent() + font.descent()) * size;
    }

    public static String strip(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == CODE && i + 1 < text.length()) i++;
            else out.append(c);
        }
        return out.toString();
    }

    private static float render(ImDrawList draw, Font font, String text, float x, float y, float size, int argb, int align, boolean shadow) {
        if (text.isEmpty() || !ImGuiManager.ready()) return x;
        float scale = ImGuiManager.guiScale();
        float pixels = pixels(size, scale);
        if (pixels < 1) return x;
        boolean coded = text.indexOf(CODE) >= 0;
        float width = measure(font, coded ? strip(text) : text, pixels);
        float left = x * scale;
        if ((align & LEFT) == 0) {
            if ((align & RIGHT) != 0) left -= width;
            else if ((align & CENTER) != 0) left -= width * 0.5F;
        }
        float originX = (float) Math.floor(left);
        float originY = (float) Math.floor(y * scale + font.align(align, pixels)) - font.baseline(pixels);
        int mark = Natives.vertexCount(draw);
        if (!coded) {
            font.im().renderText(draw, pixels, 0, 0, Colors.im(argb), -CLIP, -CLIP, CLIP, CLIP, text, null);
        } else {
            int color = argb;
            float at = 0;
            int start = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) != CODE || i + 1 >= text.length()) continue;
                if (i > start) at += segment(draw, font, text.substring(start, i), pixels, at, color);
                int index = CODES.indexOf(Character.toLowerCase(text.charAt(i + 1)));
                if (index >= 0) {
                    int rgb = COLORS[index];
                    color = (argb & 0xFF000000) | (shadow ? shade(rgb) & 0xFFFFFF : rgb);
                } else if (Character.toLowerCase(text.charAt(i + 1)) == 'r') {
                    color = argb;
                }
                start = i + 2;
                i++;
            }
            if (start < text.length()) segment(draw, font, text.substring(start), pixels, at, color);
        }
        Natives.place(draw, mark, originX, originY, 1 / scale);
        return x + width / scale;
    }

    private static float segment(ImDrawList draw, Font font, String part, float pixels, float at, int argb) {
        font.im().renderText(draw, pixels, at, 0, Colors.im(argb), -CLIP, -CLIP, CLIP, CLIP, part, null);
        return measure(font, part, pixels);
    }

    private static float measure(Font font, String text, float pixels) {
        return font.im().calcTextSizeAX(pixels, Float.MAX_VALUE, 0, text);
    }

    private static float pixels(float size, float scale) {
        return (int) (size * scale * 10.0F) / 10.0F;
    }

    private static int shade(int argb) {
        return (argb & 0xFCFCFC) >> 2 | argb & 0xFF000000;
    }
}
