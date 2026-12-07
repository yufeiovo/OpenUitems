package wtf.uitems.client.renderer.imgui;

import imgui.ImDrawList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wtf.uitems.client.renderer.post.PostSettings;

import java.util.Arrays;

public final class Effects {
    static final int GLOW = 1;
    static final int HIDDEN = 2;
    static final int BLUR = 4;

    private static final Logger LOGGER = LoggerFactory.getLogger("uitems/post");
    private static final int RANGE_SIZE = 6;

    private static @Nullable PostSettings settings;
    private static boolean failed;
    private static long[] ranges = new long[RANGE_SIZE * 16];
    private static int rangeCount;
    private static boolean glow;
    private static boolean permitted = true;

    private Effects() {
    }

    public static void use(PostSettings value) {
        settings = value;
    }

    public static boolean blurEnabled() {
        PostSettings current = settings();
        return current != null && current.blur();
    }

    public static boolean bloomEnabled() {
        PostSettings current = settings();
        return current != null && current.bloom();
    }

    public static void blur(ImDrawList draw, float minX, float minY, float maxX, float maxY, float rounding) {
        blur(draw, minX, minY, maxX, maxY, rounding, 0, 1);
    }

    public static void blur(ImDrawList draw, float minX, float minY, float maxX, float maxY, float rounding, int flags, float alpha) {
        if (alpha <= 0 || !blurEnabled()) return;
        long mark = mark(draw);
        draw.addRectFilled(minX, minY, maxX, maxY, Natives.withAlpha(0xFFFFFFFF, Math.round(255 * Math.min(alpha, 1))), rounding, flags);
        Natives.frost(draw, (int) mark);
        record(draw, mark, BLUR);
    }

    public static void shadow(ImDrawList draw, float minX, float minY, float maxX, float maxY, float rounding, int argb) {
        if (argb >>> 24 == 0 || !bloom(draw)) return;
        long mark = mark(draw);
        draw.addRectFilled(minX, minY, maxX, maxY, Colors.im(argb), rounding);
        record(draw, mark, HIDDEN | GLOW);
    }

    public static boolean bloom(ImDrawList draw) {
        return glow && permitted && !failed;
    }

    public static void permit(boolean value) {
        permitted = value;
    }

    public static long beginBloom(ImDrawList draw) {
        return mark(draw);
    }

    public static void endBloom(ImDrawList draw, long mark) {
        record(draw, mark, bloom(draw) ? GLOW : 0);
    }

    public static void endBloomOnly(ImDrawList draw, long mark) {
        record(draw, mark, HIDDEN | (bloom(draw) ? GLOW : 0));
    }

    static void beginFrame() {
        rangeCount = 0;
        permitted = true;
        glow = bloomEnabled();
    }

    static int rangeCount() {
        return rangeCount;
    }

    static boolean rangeHas(int index, int flag) {
        return (ranges[index * RANGE_SIZE + 5] & flag) != 0;
    }

    static long rangeList(int index) {
        return ranges[index * RANGE_SIZE];
    }

    static int rangeStart(int index) {
        return (int) ranges[index * RANGE_SIZE + 1];
    }

    static int rangeEnd(int index) {
        return (int) ranges[index * RANGE_SIZE + 2];
    }

    static int rangeFirstVertex(int index) {
        return (int) ranges[index * RANGE_SIZE + 3];
    }

    static int rangeLastVertex(int index) {
        return (int) ranges[index * RANGE_SIZE + 4];
    }

    static @Nullable PostSettings settings() {
        return failed ? null : settings;
    }

    static void fail(RuntimeException exception) {
        if (!failed) LOGGER.error("Post-processing stopped after an error", exception);
        failed = true;
    }

    private static long mark(ImDrawList draw) {
        return (long) Natives.indexCount(draw) << 32 | Natives.vertexCount(draw);
    }

    private static void record(ImDrawList draw, long mark, int flags) {
        int firstIndex = (int) (mark >>> 32);
        int lastIndex = Natives.indexCount(draw);
        if (flags == 0 || lastIndex <= firstIndex) return;
        if ((rangeCount + 1) * RANGE_SIZE > ranges.length) ranges = Arrays.copyOf(ranges, ranges.length * 2);
        int at = rangeCount++ * RANGE_SIZE;
        ranges[at] = draw.ptr;
        ranges[at + 1] = firstIndex;
        ranges[at + 2] = lastIndex;
        ranges[at + 3] = (int) mark;
        ranges[at + 4] = Natives.vertexCount(draw);
        ranges[at + 5] = flags;
    }
}
