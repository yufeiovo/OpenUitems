package wtf.uitems.client.renderer.imgui;

import imgui.ImDrawData;
import imgui.ImDrawList;
import org.lwjgl.system.MemoryUtil;

public final class Natives {
    static final int VERTEX_SIZE = 20;
    static final int COMMAND_SIZE = 72;
    static final int COMMAND_VERTEX_OFFSET = 32;
    static final int COMMAND_INDEX_OFFSET = 36;
    static final int COMMAND_ELEMENTS = 40;
    static final int COMMAND_CALLBACK = 48;
    static final int TEXTURE_STATUS = 4;
    static final int TEXTURE_ID = 16;
    static final int TEXTURE_WIDTH = 28;
    static final int TEXTURE_HEIGHT = 32;
    static final int TEXTURE_PIXELS = 40;
    static final int TEXTURE_UPDATES = 64;
    static final int TEXTURE_UNUSED_FRAMES = 80;
    static final int TEXTURE_DESTROY_NEXT_FRAME = 87;

    private static final int COMMAND_TEXTURE_DATA = 16;
    private static final int COMMAND_TEXTURE_ID = 24;
    private static final int FRINGE_SCALE = 208;

    private Natives() {
    }

    public static int vertexCount(ImDrawList draw) {
        return vertexCount(draw.ptr);
    }

    static int indexCount(ImDrawList draw) {
        return indexCount(draw.ptr);
    }

    static float fringe(ImDrawList draw) {
        return MemoryUtil.memGetFloat(draw.ptr + FRINGE_SCALE);
    }

    static void fringe(ImDrawList draw, float value) {
        MemoryUtil.memPutFloat(draw.ptr + FRINGE_SCALE, value);
    }

    static void place(ImDrawList draw, int firstVertex, float dx, float dy, float factor) {
        long list = draw.ptr;
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            MemoryUtil.memPutFloat(vertex, (MemoryUtil.memGetFloat(vertex) + dx) * factor);
            MemoryUtil.memPutFloat(vertex + 4, (MemoryUtil.memGetFloat(vertex + 4) + dy) * factor);
        }
    }

    static void frost(ImDrawList draw, int firstVertex) {
        long list = draw.ptr;
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            MemoryUtil.memPutFloat(vertex + 8, -1.0F);
            MemoryUtil.memPutFloat(vertex + 12, -1.0F);
        }
    }

    public static void transform(ImDrawList draw, int firstVertex, float pivotX, float pivotY, float zoom, float alpha) {
        long list = draw.ptr;
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            MemoryUtil.memPutFloat(vertex, pivotX + (MemoryUtil.memGetFloat(vertex) - pivotX) * zoom);
            MemoryUtil.memPutFloat(vertex + 4, pivotY + (MemoryUtil.memGetFloat(vertex + 4) - pivotY) * zoom);
            int color = MemoryUtil.memGetInt(vertex + 16);
            MemoryUtil.memPutInt(vertex + 16, withAlpha(color, Math.round((color >>> 24) * alpha)));
        }
    }

    public static void rotate(ImDrawList draw, int firstVertex, float pivotX, float pivotY, float angle) {
        long list = draw.ptr;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            float dx = MemoryUtil.memGetFloat(vertex) - pivotX;
            float dy = MemoryUtil.memGetFloat(vertex + 4) - pivotY;
            MemoryUtil.memPutFloat(vertex, pivotX + dx * cos - dy * sin);
            MemoryUtil.memPutFloat(vertex + 4, pivotY + dx * sin + dy * cos);
        }
    }

    public static void gradient(ImDrawList draw, int firstVertex, float x0, float y0, float x1, float y1, int from, int to) {
        long list = draw.ptr;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = Math.max(1.0E-6F, dx * dx + dy * dy);
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            float t = Math.clamp(((MemoryUtil.memGetFloat(vertex) - x0) * dx + (MemoryUtil.memGetFloat(vertex + 4) - y0) * dy) / length, 0.0F, 1.0F);
            int fringe = MemoryUtil.memGetInt(vertex + 16) >>> 24;
            int out = 0;
            for (int shift = 0; shift < 32; shift += 8) {
                out |= Math.round((from >>> shift & 0xFF) + ((to >>> shift & 0xFF) - (from >>> shift & 0xFF)) * t) << shift;
            }
            MemoryUtil.memPutInt(vertex + 16, withAlpha(out, (out >>> 24) * fringe / 255));
        }
    }

    public static void radial(ImDrawList draw, int firstVertex, float centerX, float centerY, float radius, int inner, int outer) {
        long list = draw.ptr;
        float limit = Math.max(1.0E-6F, radius);
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            float dx = MemoryUtil.memGetFloat(vertex) - centerX;
            float dy = MemoryUtil.memGetFloat(vertex + 4) - centerY;
            float t = Math.clamp((float) Math.sqrt(dx * dx + dy * dy) / limit, 0.0F, 1.0F);
            int fringe = MemoryUtil.memGetInt(vertex + 16) >>> 24;
            int out = 0;
            for (int shift = 0; shift < 32; shift += 8) {
                out |= Math.round((inner >>> shift & 0xFF) + ((outer >>> shift & 0xFF) - (inner >>> shift & 0xFF)) * t) << shift;
            }
            MemoryUtil.memPutInt(vertex + 16, withAlpha(out, (out >>> 24) * fringe / 255));
        }
    }

    static void shade(ImDrawList draw, int firstVertex, float centerX, float centerY, float halfWidth, float halfHeight, float radius,
                      float start, float span, int color) {
        long list = draw.ptr;
        int rgb = color & 0x00FFFFFF;
        float alpha = (color >>> 24) / 255.0F;
        float coreX = halfWidth - radius;
        float coreY = halfHeight - radius;
        long vertex = vertices(list) + (long) firstVertex * VERTEX_SIZE;
        for (int i = vertexCount(list) - firstVertex; i > 0; i--, vertex += VERTEX_SIZE) {
            float qx = Math.abs(MemoryUtil.memGetFloat(vertex) - centerX) - coreX;
            float qy = Math.abs(MemoryUtil.memGetFloat(vertex + 4) - centerY) - coreY;
            float ox = Math.max(qx, 0);
            float oy = Math.max(qy, 0);
            float distance = (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - radius;
            float fade = 1 - Math.clamp((distance - start) / span, 0.0F, 1.0F);
            int coverage = MemoryUtil.memGetInt(vertex + 16) >>> 24;
            MemoryUtil.memPutInt(vertex + 16, rgb | Math.round(alpha * fade * coverage) << 24);
        }
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.clamp(alpha, 0, 255) << 24);
    }

    static int commandCount(long list) {
        return MemoryUtil.memGetInt(list);
    }

    static long commands(long list) {
        return MemoryUtil.memGetAddress(list + 8);
    }

    static int indexCount(long list) {
        return MemoryUtil.memGetInt(list + 16);
    }

    static long indices(long list) {
        return MemoryUtil.memGetAddress(list + 24);
    }

    static int vertexCount(long list) {
        return MemoryUtil.memGetInt(list + 32);
    }

    static long vertices(long list) {
        return MemoryUtil.memGetAddress(list + 40);
    }

    static long textureId(long command) {
        long data = MemoryUtil.memGetAddress(command + COMMAND_TEXTURE_DATA);
        return data != 0 ? MemoryUtil.memGetLong(data + TEXTURE_ID) : MemoryUtil.memGetLong(command + COMMAND_TEXTURE_ID);
    }

    static int listCount(ImDrawData data) {
        return MemoryUtil.memGetInt(data.ptr + 4);
    }

    static long list(ImDrawData data, int index) {
        return MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(data.ptr + 24) + 8L * index);
    }

    static int totalVertices(ImDrawData data) {
        return MemoryUtil.memGetInt(data.ptr + 12);
    }

    static int totalIndices(ImDrawData data) {
        return MemoryUtil.memGetInt(data.ptr + 8);
    }

    static long textures(ImDrawData data) {
        return MemoryUtil.memGetAddress(data.ptr + 64);
    }

    static boolean matchesDrawData(ImDrawData data) {
        if (ImDrawData.sizeOfImDrawVert() != VERTEX_SIZE || listCount(data) != data.getCmdListsCount()) return false;
        for (int n = 0; n < data.getCmdListsCount(); n++) {
            long list = list(data, n);
            if (commandCount(list) != data.getCmdListCmdBufferSize(n)) return false;
            if (vertexCount(list) != data.getCmdListVtxBufferSize(n) || indexCount(list) != data.getCmdListIdxBufferSize(n)) return false;
            long command = commands(list);
            for (int c = 0; c < data.getCmdListCmdBufferSize(n); c++, command += COMMAND_SIZE) {
                if (MemoryUtil.memGetInt(command + COMMAND_ELEMENTS) != data.getCmdListCmdBufferElemCount(n, c)) return false;
                if (MemoryUtil.memGetInt(command + COMMAND_INDEX_OFFSET) != data.getCmdListCmdBufferIdxOffset(n, c)) return false;
                if (MemoryUtil.memGetInt(command + COMMAND_VERTEX_OFFSET) != data.getCmdListCmdBufferVtxOffset(n, c)) return false;
            }
        }
        return true;
    }
}
