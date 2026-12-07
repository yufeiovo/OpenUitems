package wtf.uitems.client.renderer.imgui;

import imgui.ImDrawList;
import imgui.flag.ImDrawFlags;

public final class Draw {
    private Draw() {
    }

    public static void rect(ImDrawList draw, float x, float y, float width, float height, int argb) {
        if (argb >>> 24 == 0) return;
        draw.addRectFilled(x, y, x + width, y + height, Colors.im(argb));
    }

    public static void rounded(ImDrawList draw, float x, float y, float width, float height, float radius, int argb) {
        if (argb >>> 24 == 0) return;
        draw.addRectFilled(x, y, x + width, y + height, Colors.im(argb), clamp(radius, width, height));
    }

    public static void rounded(ImDrawList draw, float x, float y, float width, float height,
                               float topLeft, float topRight, float bottomRight, float bottomLeft, int argb) {
        if (argb >>> 24 == 0) return;
        corners(draw, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        draw.pathFillConvex(Colors.im(argb));
    }

    public static void outline(ImDrawList draw, float x, float y, float width, float height, float radius, float thickness, int argb) {
        if (argb >>> 24 == 0) return;
        float scale = ImGuiManager.scale();
        float previous = Natives.fringe(draw);
        int mark = device(draw);
        draw.pathRect(x * scale, y * scale, (x + width) * scale, (y + height) * scale, clamp(radius, width, height) * scale, 0);
        stroke(draw, argb, thickness * scale, true);
        restore(draw, mark, previous, scale);
    }

    public static void frame(ImDrawList draw, float x, float y, float width, float height, float thickness, int argb) {
        float side = Math.max(0, height - thickness * 2);
        rect(draw, x, y, width, thickness, argb);
        rect(draw, x, y + height - thickness, width, thickness, argb);
        rect(draw, x, y + thickness, thickness, side, argb);
        rect(draw, x + width - thickness, y + thickness, thickness, side, argb);
    }

    public static void gradient(ImDrawList draw, float x, float y, float width, float height, float radius, int from, int to, float degrees) {
        int first = Natives.vertexCount(draw);
        draw.addRectFilled(x, y, x + width, y + height, 0xFFFFFFFF, clamp(radius, width, height));
        shade(draw, first, x, y, width, height, from, to, degrees);
    }

    public static void gradient(ImDrawList draw, float x, float y, float width, float height,
                                float topLeft, float topRight, float bottomRight, float bottomLeft, int from, int to, float degrees) {
        int first = Natives.vertexCount(draw);
        corners(draw, x, y, width, height, topLeft, topRight, bottomRight, bottomLeft);
        draw.pathFillConvex(0xFFFFFFFF);
        shade(draw, first, x, y, width, height, from, to, degrees);
    }

    public static void gradientOutline(ImDrawList draw, float x, float y, float width, float height, float radius, float thickness,
                                       int from, int to, float x0, float y0, float x1, float y1) {
        float scale = ImGuiManager.scale();
        float previous = Natives.fringe(draw);
        int first = device(draw);
        draw.pathRect(x * scale, y * scale, (x + width) * scale, (y + height) * scale, clamp(radius, width, height) * scale, 0);
        float pixels = thickness * scale;
        draw.pathStroke(pixels < 1 ? Colors.im(0xFFFFFFFF, pixels) : 0xFFFFFFFF, ImDrawFlags.Closed, Math.max(pixels, 1));
        restore(draw, first, previous, scale);
        Natives.gradient(draw, first, x0, y0, x1, y1, Colors.im(from), Colors.im(to));
    }

    public static void hue(ImDrawList draw, float x, float y, float width, float height) {
        float step = height / 6;
        for (int i = 0; i < 6; i++) {
            int top = Colors.im(0xFF000000 | java.awt.Color.HSBtoRGB(i / 6F, 1, 1));
            int bottom = Colors.im(0xFF000000 | java.awt.Color.HSBtoRGB((i + 1) / 6F, 1, 1));
            float y0 = y + step * i;
            draw.addRectFilledMultiColor(x, y0, x + width, y0 + step, top, top, bottom, bottom);
        }
    }

    public static void circle(ImDrawList draw, float centerX, float centerY, float radius, int argb) {
        if (argb >>> 24 == 0) return;
        draw.addCircleFilled(centerX, centerY, radius, Colors.im(argb));
    }

    public static void radial(ImDrawList draw, float centerX, float centerY, float radius, int inner, int outer) {
        int first = Natives.vertexCount(draw);
        draw.addCircleFilled(centerX, centerY, radius, 0xFFFFFFFF);
        Natives.radial(draw, first, centerX, centerY, radius, Colors.im(inner), Colors.im(outer));
    }

    public static void arc(ImDrawList draw, float centerX, float centerY, float radius, float thickness, float startDegrees, float endDegrees, int argb) {
        if (argb >>> 24 == 0) return;
        float scale = ImGuiManager.scale();
        float previous = Natives.fringe(draw);
        int mark = device(draw);
        draw.pathArcTo(centerX * scale, centerY * scale, radius * scale, (float) Math.toRadians(startDegrees), (float) Math.toRadians(endDegrees));
        stroke(draw, argb, thickness * scale, false);
        restore(draw, mark, previous, scale);
    }

    public static void capsuleProgress(ImDrawList draw, float x, float y, float width, float height, float radius, float thickness,
                                       float start, float end, int argb) {
        if (argb >>> 24 == 0) return;
        float scale = ImGuiManager.scale();
        x *= scale;
        y *= scale;
        width *= scale;
        height *= scale;
        float r = Math.min(radius * scale, Math.min(width, height) / 2);
        float straightW = width - 2 * r;
        float straightH = height - 2 * r;
        float arc = (float) (Math.PI * r / 2);
        float total = 2 * straightW + 2 * straightH + 4 * arc;
        float from = total * Math.clamp(start, 0, 1);
        float to = total * Math.clamp(end, 0, 1);
        if (from >= to) return;
        float previous = Natives.fringe(draw);
        int mark = device(draw);
        float at = 0;
        at = line(draw, x + r, y, x + r + straightW, y, at, straightW, from, to);
        at = corner(draw, x + width - r, y + r, r, (float) (-Math.PI / 2), at, arc, from, to);
        at = line(draw, x + width, y + r, x + width, y + r + straightH, at, straightH, from, to);
        at = corner(draw, x + width - r, y + height - r, r, 0, at, arc, from, to);
        at = line(draw, x + width - r, y + height, x + r, y + height, at, straightW, from, to);
        at = corner(draw, x + r, y + height - r, r, (float) (Math.PI / 2), at, arc, from, to);
        at = line(draw, x, y + height - r, x, y + r, at, straightH, from, to);
        corner(draw, x + r, y + r, r, (float) Math.PI, at, arc, from, to);
        stroke(draw, argb, thickness * scale, false);
        restore(draw, mark, previous, scale);
    }

    public static void softShadow(ImDrawList draw, float x, float y, float width, float height, float radius, float feather, float spread, int argb) {
        if (argb >>> 24 == 0) return;
        float r = clamp(radius, width, height);
        float half = Math.max(feather, 0.01F) / 2;
        float solid = spread - half;
        int color = Colors.im(argb);
        if (solid > 0) ring(draw, x, y, width, height, r, 0, solid, color);
        int mark = Natives.vertexCount(draw);
        ring(draw, x, y, width, height, r, Math.max(solid, 0), spread + half, 0xFFFFFFFF);
        Natives.shade(draw, mark, x + width / 2, y + height / 2, width / 2 + spread, height / 2 + spread, r + spread, -half, half * 2, color);
    }

    public static void clip(ImDrawList draw, float x, float y, float width, float height) {
        draw.pushClipRect(x, y, x + width, y + height, true);
    }

    public static void unclip(ImDrawList draw) {
        draw.popClipRect();
    }

    public static int mark(ImDrawList draw) {
        return Natives.vertexCount(draw);
    }

    public static void fade(ImDrawList draw, int mark, float alpha) {
        if (alpha >= 1) return;
        Natives.transform(draw, mark, 0, 0, 1, Math.max(0, alpha));
    }

    public static void zoom(ImDrawList draw, int mark, float pivotX, float pivotY, float factor) {
        if (factor == 1) return;
        Natives.transform(draw, mark, pivotX, pivotY, factor, 1);
    }

    public static void turn(ImDrawList draw, int mark, float pivotX, float pivotY, float degrees) {
        if (degrees == 0) return;
        Natives.rotate(draw, mark, pivotX, pivotY, (float) Math.toRadians(degrees));
    }

    public static int roundingFlags(boolean topLeft, boolean topRight, boolean bottomRight, boolean bottomLeft) {
        int flags = 0;
        if (topLeft) flags |= ImDrawFlags.RoundCornersTopLeft;
        if (topRight) flags |= ImDrawFlags.RoundCornersTopRight;
        if (bottomRight) flags |= ImDrawFlags.RoundCornersBottomRight;
        if (bottomLeft) flags |= ImDrawFlags.RoundCornersBottomLeft;
        return flags == 0 ? ImDrawFlags.RoundCornersNone : flags;
    }

    private static void shade(ImDrawList draw, int first, float x, float y, float width, float height, int from, int to, float degrees) {
        double angle = Math.toRadians(degrees);
        float dx = (float) Math.cos(angle) * width / 2;
        float dy = (float) Math.sin(angle) * height / 2;
        float cx = x + width / 2;
        float cy = y + height / 2;
        Natives.gradient(draw, first, cx - dx, cy - dy, cx + dx, cy + dy, Colors.im(from), Colors.im(to));
    }

    private static void corners(ImDrawList draw, float x, float y, float width, float height,
                                float topLeft, float topRight, float bottomRight, float bottomLeft) {
        float limit = Math.min(width, height) / 2;
        draw.pathClear();
        cornerPath(draw, x, y, Math.min(topLeft, limit), 6, 9);
        cornerPath(draw, x + width, y, Math.min(topRight, limit), 9, 12);
        cornerPath(draw, x + width, y + height, Math.min(bottomRight, limit), 0, 3);
        cornerPath(draw, x, y + height, Math.min(bottomLeft, limit), 3, 6);
    }

    private static void cornerPath(ImDrawList draw, float cornerX, float cornerY, float radius, int from, int to) {
        if (radius <= 0) {
            draw.pathLineTo(cornerX, cornerY);
            return;
        }
        float cx = from == 6 || from == 3 ? cornerX + radius : cornerX - radius;
        float cy = from == 6 || from == 9 ? cornerY + radius : cornerY - radius;
        draw.pathArcToFast(cx, cy, radius, from, to);
    }

    private static float line(ImDrawList draw, float x1, float y1, float x2, float y2, float at, float length, float from, float to) {
        if (length <= 0 || from >= at + length || to <= at) return at + Math.max(0, length);
        float t1 = Math.max(0, from - at) / length;
        float t2 = Math.min(length, to - at) / length;
        draw.pathLineTo(x1 + (x2 - x1) * t1, y1 + (y2 - y1) * t1);
        draw.pathLineTo(x1 + (x2 - x1) * t2, y1 + (y2 - y1) * t2);
        return at + length;
    }

    private static float corner(ImDrawList draw, float cx, float cy, float r, float startAngle, float at, float length, float from, float to) {
        if (length <= 0 || from >= at + length || to <= at) return at + Math.max(0, length);
        float sweep = (float) (Math.PI / 2);
        float t1 = Math.max(0, from - at) / length;
        float t2 = Math.min(length, to - at) / length;
        draw.pathArcTo(cx, cy, r, startAngle + sweep * t1, startAngle + sweep * t2);
        return at + length;
    }

    private static void ring(ImDrawList draw, float x, float y, float width, float height, float radius, float from, float to, int color) {
        float mid = (from + to) / 2;
        draw.pathClear();
        draw.pathRect(x - mid, y - mid, x + width + mid, y + height + mid, radius + mid, 0);
        draw.pathStroke(color, ImDrawFlags.Closed, to - from);
    }

    private static int device(ImDrawList draw) {
        Natives.fringe(draw, 1);
        draw.pathClear();
        return Natives.vertexCount(draw);
    }

    private static void stroke(ImDrawList draw, int argb, float pixels, boolean closed) {
        int color = pixels < 1 ? Colors.im(argb, pixels) : Colors.im(argb);
        draw.pathStroke(color, closed ? ImDrawFlags.Closed : 0, Math.max(pixels, 1));
    }

    private static void restore(ImDrawList draw, int mark, float fringe, float scale) {
        Natives.place(draw, mark, 0, 0, 1 / scale);
        Natives.fringe(draw, fringe);
    }

    private static float clamp(float radius, float width, float height) {
        return Math.max(0, Math.min(radius, Math.min(width, height) / 2));
    }
}
