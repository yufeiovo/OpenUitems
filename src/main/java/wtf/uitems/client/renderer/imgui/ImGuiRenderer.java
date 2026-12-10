package wtf.uitems.client.renderer.imgui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import imgui.ImDrawData;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import wtf.uitems.client.renderer.post.Area;
import wtf.uitems.client.renderer.post.PostProcessor;
import wtf.uitems.client.renderer.post.PostSettings;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

import static wtf.uitems.client.Constants.mc;

final class ImGuiRenderer {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(pipeline("imgui")
            .withBlend(BlendFunction.TRANSLUCENT)
            .build());
    private static final RenderPipeline MASK = RenderPipelines.register(pipeline("imgui_mask")
            .withShaderDefine("MASK")
            .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA))
            .build());
    private static final int VERTEX_SIZE = 24;
    private static final float CAPTURE_MARGIN = 32;
    private static final int[] NO_SCOPES = new int[0];
    private static final int STATUS_OK = 0;
    private static final int STATUS_DESTROYED = 1;
    private static final int STATUS_WANT_CREATE = 2;
    private static final int STATUS_WANT_UPDATES = 3;
    private static final int STATUS_WANT_DESTROY = 4;

    private final Map<Long, Texture> textures = new HashMap<>();
    private final ProjectionMatrix2 projection = new ProjectionMatrix2("imgui", 1000.0F, 11000.0F, true);
    private final VertexFormat.IndexType indexType = ImDrawData.sizeOfImDrawIdx() == 2 ? VertexFormat.IndexType.SHORT : VertexFormat.IndexType.INT;
    private final PostProcessor post = new PostProcessor();
    private @Nullable Texture empty;
    private @Nullable GpuBuffer vertexBuffer;
    private @Nullable GpuBuffer indexBuffer;
    private @Nullable ImDrawData data;
    private @Nullable Bindings bindings;
    private Area predicted = Area.EMPTY;
    private float scale = 1;
    private long nextId = 1;

    void capture(int frame) {
        PostSettings settings = Effects.settings();
        if (settings == null || predicted.isEmpty()) return;
        try {
            post.capture(RenderSystem.getDevice().createCommandEncoder(), mc.getFramebuffer(), predicted, CAPTURE_MARGIN, settings.blurRadius(), frame);
        } catch (RuntimeException exception) {
            Effects.fail(exception);
        }
    }

    boolean prepare(ImDrawData drawData, float scale, int frame) {
        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        updateTextures(drawData, device, encoder);
        this.scale = scale;
        data = null;
        bindings = null;
        PostSettings settings = Effects.settings();
        if (settings == null) post.close();
        if (!upload(drawData, device, encoder)) {
            predicted = Area.EMPTY;
            post.idle(frame);
            return false;
        }
        resolve(drawData);
        Framebuffer target = mc.getFramebuffer();
        predicted = settings != null ? blurArea() : Area.EMPTY;
        GpuTextureView frost = null;
        if (!predicted.isEmpty()) {
            try {
                frost = post.blur(encoder, target, predicted, settings.blurRadius(), frame);
            } catch (RuntimeException exception) {
                Effects.fail(exception);
            }
        }
        Bindings current = bind(encoder, target, frost);
        Area glow = settings != null && Effects.settings() != null ? glowArea() : Area.EMPTY;
        if (!glow.isEmpty()) {
            try {
                post.bloom(encoder, target, glow, settings.bloomRadius(), frame, pass -> mask(pass, drawData, target, current));
            } catch (RuntimeException exception) {
                Effects.fail(exception);
            }
        }
        post.idle(frame);
        bindings = current;
        data = drawData;
        return true;
    }

    void draw(long list) {
        ImDrawData current = data;
        Bindings bound = bindings;
        if (current == null || bound == null || vertexBuffer == null || indexBuffer == null) return;
        int globalVertex = 0;
        int globalIndex = 0;
        for (int n = 0; n < Natives.listCount(current); n++) {
            long at = Natives.list(current, n);
            if (at == list) {
                run(at, globalVertex, globalIndex, bound);
                return;
            }
            globalVertex += Natives.vertexCount(at);
            globalIndex += Natives.indexCount(at);
        }
    }

    private void run(long list, int globalVertex, int globalIndex, Bindings bound) {
        if (!drawsAny(list)) return;
        Framebuffer target = mc.getFramebuffer();
        GpuTextureView color = target.getColorAttachmentView();
        if (color == null) return;
        int[] hidden = scopes(list, Effects.HIDDEN);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass opened = encoder.createRenderPass(() -> "ImGui", color, OptionalInt.empty())) {
            Pass pass = new Pass(opened, PIPELINE, target, bound);
            long command = Natives.commands(list);
            for (int c = Natives.commandCount(list); c > 0; c--, command += Natives.COMMAND_SIZE) {
                if (skipped(command)) continue;
                GpuTextureView view = view(Natives.textureId(command));
                if (view == null) continue;
                int at = first(command);
                int last = at + elements(command);
                for (int h = 0; h < hidden.length && at < last; h += 2) {
                    if (hidden[h + 1] <= at) continue;
                    if (hidden[h] >= last) break;
                    if (hidden[h] > at) pass.draw(command, globalVertex, globalIndex, at, hidden[h] - at, view);
                    at = hidden[h + 1];
                }
                if (at < last) pass.draw(command, globalVertex, globalIndex, at, last - at, view);
            }
        }
    }

    private void mask(RenderPass opened, ImDrawData drawData, Framebuffer target, Bindings bound) {
        Pass pass = new Pass(opened, MASK, target, bound);
        int globalVertex = 0;
        int globalIndex = 0;
        for (int n = 0; n < Natives.listCount(drawData); n++) {
            long list = Natives.list(drawData, n);
            int[] scopes = scopes(list, Effects.GLOW);
            long command = Natives.commands(list);
            for (int c = scopes.length == 0 ? 0 : Natives.commandCount(list); c > 0; c--, command += Natives.COMMAND_SIZE) {
                if (skipped(command)) continue;
                GpuTextureView view = view(Natives.textureId(command));
                if (view == null) continue;
                int first = first(command);
                int last = first + elements(command);
                for (int s = 0; s < scopes.length; s += 2) {
                    int from = Math.max(first, scopes[s]);
                    int to = Math.min(last, scopes[s + 1]);
                    if (to > from) pass.draw(command, globalVertex, globalIndex, from, to - from, view);
                }
            }
            globalVertex += Natives.vertexCount(list);
            globalIndex += Natives.indexCount(list);
        }
    }

    private static int[] scopes(long list, int flag) {
        int count = 0;
        for (int i = 0; i < Effects.rangeCount(); i++) {
            if (Effects.rangeList(i) == list && Effects.rangeHas(i, flag)) count++;
        }
        if (count == 0) return NO_SCOPES;
        int[] out = new int[count * 2];
        int size = 0;
        for (int i = 0; i < Effects.rangeCount(); i++) {
            if (Effects.rangeList(i) != list || !Effects.rangeHas(i, flag)) continue;
            int at = size;
            while (at > 0 && out[at - 2] > Effects.rangeStart(i)) {
                out[at] = out[at - 2];
                out[at + 1] = out[at - 1];
                at -= 2;
            }
            out[at] = Effects.rangeStart(i);
            out[at + 1] = Effects.rangeEnd(i);
            size += 2;
        }
        int merged = 0;
        for (int i = 0; i < size; i += 2) {
            if (merged > 0 && out[i] <= out[merged - 1]) {
                out[merged - 1] = Math.max(out[merged - 1], out[i + 1]);
            } else {
                out[merged] = out[i];
                out[merged + 1] = out[i + 1];
                merged += 2;
            }
        }
        return merged == size ? out : Arrays.copyOf(out, merged);
    }

    private Area blurArea() {
        Area area = Area.EMPTY;
        for (int i = 0; i < Effects.rangeCount(); i++) {
            if (!Effects.rangeHas(i, Effects.BLUR)) continue;
            long list = Effects.rangeList(i);
            area = area.union(span(list, Effects.rangeFirstVertex(i), Effects.rangeLastVertex(i)).intersect(clip(list, Effects.rangeStart(i))));
        }
        return area;
    }

    private Area glowArea() {
        Area area = Area.EMPTY;
        for (int i = 0; i < Effects.rangeCount(); i++) {
            if (Effects.rangeHas(i, Effects.GLOW)) area = area.union(span(Effects.rangeList(i), Effects.rangeFirstVertex(i), Effects.rangeLastVertex(i)));
        }
        return area;
    }

    private Area clip(long list, int index) {
        long command = Natives.commands(list);
        for (int c = Natives.commandCount(list); c > 0; c--, command += Natives.COMMAND_SIZE) {
            int first = first(command);
            if (index >= first && index < first + elements(command)) {
                return new Area(MemoryUtil.memGetFloat(command), MemoryUtil.memGetFloat(command + 4),
                        MemoryUtil.memGetFloat(command + 8), MemoryUtil.memGetFloat(command + 12)).scale(scale);
            }
        }
        return Area.EMPTY;
    }

    private Area span(long list, int firstVertex, int lastVertex) {
        int end = Math.min(lastVertex, Natives.vertexCount(list));
        if (end <= firstVertex) return Area.EMPTY;
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        long vertex = Natives.vertices(list) + (long) firstVertex * Natives.VERTEX_SIZE;
        for (int i = firstVertex; i < end; i++, vertex += Natives.VERTEX_SIZE) {
            float x = MemoryUtil.memGetFloat(vertex);
            float y = MemoryUtil.memGetFloat(vertex + 4);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        return new Area(minX, minY, maxX, maxY).scale(scale);
    }

    private void resolve(ImDrawData drawData) {
        for (int n = 0; n < Natives.listCount(drawData); n++) {
            long list = Natives.list(drawData, n);
            long command = Natives.commands(list);
            for (int c = Natives.commandCount(list); c > 0; c--, command += Natives.COMMAND_SIZE) {
                if (!skipped(command)) view(Natives.textureId(command));
            }
        }
    }

    private static boolean drawsAny(long list) {
        long command = Natives.commands(list);
        for (int c = Natives.commandCount(list); c > 0; c--, command += Natives.COMMAND_SIZE) {
            if (!skipped(command)) return true;
        }
        return false;
    }

    private Bindings bind(CommandEncoder encoder, Framebuffer target, @Nullable GpuTextureView frost) {
        Matrix4f view = new Matrix4f().translation(0.0F, 0.0F, -11000.0F).scale(scale, scale, 1.0F);
        Vector3f step = frost == null ? new Vector3f() : new Vector3f(post.frostX(), post.frostY(), 0.0F);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().write(view, new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), step, new Matrix4f(), 0.0F);
        return new Bindings(projection.set(target.textureWidth, target.textureHeight), transforms, frost == null ? empty(encoder) : frost);
    }

    private boolean upload(ImDrawData drawData, GpuDevice device, CommandEncoder encoder) {
        int totalVertices = Natives.totalVertices(drawData);
        int totalIndices = Natives.totalIndices(drawData);
        if (totalVertices == 0 || totalIndices == 0) return false;
        int vertexBytes = totalVertices * VERTEX_SIZE;
        int indexBytes = totalIndices * indexType.size;
        ByteBuffer vertices = MemoryUtil.memAlloc(vertexBytes);
        ByteBuffer indices = MemoryUtil.memAlloc(indexBytes);
        try {
            long vertexOut = MemoryUtil.memAddress(vertices);
            long indexOut = MemoryUtil.memAddress(indices);
            for (int n = 0; n < Natives.listCount(drawData); n++) {
                long list = Natives.list(drawData, n);
                long vertex = Natives.vertices(list);
                for (int i = Natives.vertexCount(list); i > 0; i--, vertex += Natives.VERTEX_SIZE, vertexOut += VERTEX_SIZE) {
                    MemoryUtil.memPutLong(vertexOut, MemoryUtil.memGetLong(vertex));
                    MemoryUtil.memPutInt(vertexOut + 8, 0);
                    MemoryUtil.memPutLong(vertexOut + 12, MemoryUtil.memGetLong(vertex + 8));
                    MemoryUtil.memPutInt(vertexOut + 20, MemoryUtil.memGetInt(vertex + 16));
                }
                long bytes = (long) Natives.indexCount(list) * indexType.size;
                MemoryUtil.memCopy(Natives.indices(list), indexOut, bytes);
                indexOut += bytes;
            }
            vertexBuffer = fit(device, vertexBuffer, "ImGui vertices", GpuBuffer.USAGE_VERTEX, vertexBytes);
            indexBuffer = fit(device, indexBuffer, "ImGui indices", GpuBuffer.USAGE_INDEX, indexBytes);
            encoder.writeToBuffer(vertexBuffer.slice(0, vertexBytes), vertices);
            encoder.writeToBuffer(indexBuffer.slice(0, indexBytes), indices);
        } finally {
            MemoryUtil.memFree(vertices);
            MemoryUtil.memFree(indices);
        }
        return true;
    }

    private static GpuBuffer fit(GpuDevice device, @Nullable GpuBuffer current, String name, int usage, int bytes) {
        if (current != null && current.size() >= bytes) return current;
        if (current != null) current.close();
        return device.createBuffer(() -> name, usage | GpuBuffer.USAGE_COPY_DST, Integer.highestOneBit(Math.max(bytes, 4096) - 1) << 1);
    }

    private GpuTextureView empty(CommandEncoder encoder) {
        Texture current = empty;
        if (current == null) {
            GpuDevice device = RenderSystem.getDevice();
            GpuTexture texture = device.createTexture("ImGui empty", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, 1, 1, 1, 1);
            ByteBuffer pixel = MemoryUtil.memCalloc(4);
            try {
                encoder.writeToTexture(texture, pixel, NativeImage.Format.RGBA, 0, 0, 0, 0, 1, 1);
            } finally {
                MemoryUtil.memFree(pixel);
            }
            current = new Texture(texture, device.createTextureView(texture));
            empty = current;
        }
        return current.view();
    }

    private @Nullable GpuTextureView view(long id) {
        Texture texture = textures.get(id);
        if (texture != null) return texture.view();
        AbstractTexture external = Textures.texture(id);
        return external == null ? null : external.getGlTextureView();
    }

    private void updateTextures(ImDrawData drawData, GpuDevice device, CommandEncoder encoder) {
        long vector = Natives.textures(drawData);
        if (vector == 0) return;
        long items = MemoryUtil.memGetAddress(vector + 8);
        for (int i = 0, n = MemoryUtil.memGetInt(vector); i < n; i++) {
            long texture = MemoryUtil.memGetAddress(items + 8L * i);
            switch (MemoryUtil.memGetInt(texture + Natives.TEXTURE_STATUS)) {
                case STATUS_WANT_CREATE -> create(texture, device, encoder);
                case STATUS_WANT_UPDATES -> update(texture, encoder);
                case STATUS_WANT_DESTROY -> {
                    if (MemoryUtil.memGetInt(texture + Natives.TEXTURE_UNUSED_FRAMES) > 0) destroy(texture);
                }
                default -> {
                }
            }
        }
    }

    private void create(long texture, GpuDevice device, CommandEncoder encoder) {
        int width = MemoryUtil.memGetInt(texture + Natives.TEXTURE_WIDTH);
        int height = MemoryUtil.memGetInt(texture + Natives.TEXTURE_HEIGHT);
        GpuTexture gpu = device.createTexture("ImGui texture", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, width, height, 1, 1);
        gpu.setTextureFilter(FilterMode.LINEAR, false);
        GpuTextureView view = device.createTextureView(gpu);
        ByteBuffer pixels = MemoryUtil.memByteBuffer(MemoryUtil.memGetAddress(texture + Natives.TEXTURE_PIXELS), width * height * 4);
        encoder.writeToTexture(gpu, pixels, NativeImage.Format.RGBA, 0, 0, 0, 0, width, height);
        long id = nextId++;
        textures.put(id, new Texture(gpu, view));
        MemoryUtil.memPutLong(texture + Natives.TEXTURE_ID, id);
        MemoryUtil.memPutInt(texture + Natives.TEXTURE_STATUS, STATUS_OK);
    }

    private void update(long texture, CommandEncoder encoder) {
        Texture target = textures.get(MemoryUtil.memGetLong(texture + Natives.TEXTURE_ID));
        if (target != null) {
            int width = MemoryUtil.memGetInt(texture + Natives.TEXTURE_WIDTH);
            long pixels = MemoryUtil.memGetAddress(texture + Natives.TEXTURE_PIXELS);
            long rects = MemoryUtil.memGetAddress(texture + Natives.TEXTURE_UPDATES + 8);
            for (int i = 0, n = MemoryUtil.memGetInt(texture + Natives.TEXTURE_UPDATES); i < n; i++) {
                long rect = rects + 8L * i;
                int x = MemoryUtil.memGetShort(rect) & 0xFFFF;
                int y = MemoryUtil.memGetShort(rect + 2) & 0xFFFF;
                int w = MemoryUtil.memGetShort(rect + 4) & 0xFFFF;
                int h = MemoryUtil.memGetShort(rect + 6) & 0xFFFF;
                if (w == 0 || h == 0) continue;
                ByteBuffer region = MemoryUtil.memAlloc(w * h * 4);
                try {
                    long out = MemoryUtil.memAddress(region);
                    for (int row = 0; row < h; row++) {
                        MemoryUtil.memCopy(pixels + ((long) (y + row) * width + x) * 4, out + (long) row * w * 4, (long) w * 4);
                    }
                    encoder.writeToTexture(target.texture(), region, NativeImage.Format.RGBA, 0, 0, x, y, w, h);
                } finally {
                    MemoryUtil.memFree(region);
                }
            }
        }
        MemoryUtil.memPutInt(texture + Natives.TEXTURE_STATUS, STATUS_OK);
    }

    private void destroy(long texture) {
        Texture removed = textures.remove(MemoryUtil.memGetLong(texture + Natives.TEXTURE_ID));
        if (removed != null) {
            removed.view().close();
            removed.texture().close();
        }
        MemoryUtil.memPutLong(texture + Natives.TEXTURE_ID, 0);
        boolean recreate = MemoryUtil.memGetByte(texture + Natives.TEXTURE_DESTROY_NEXT_FRAME) == 0
                && MemoryUtil.memGetAddress(texture + Natives.TEXTURE_PIXELS) != 0;
        MemoryUtil.memPutInt(texture + Natives.TEXTURE_STATUS, recreate ? STATUS_WANT_CREATE : STATUS_DESTROYED);
    }

    private static RenderPipeline.Builder pipeline(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("uitems", "pipeline/" + name))
                .withVertexShader("core/position_tex_color")
                .withFragmentShader(Identifier.of("uitems", "core/imgui"))
                .withSampler("Sampler0")
                .withSampler("Sampler1")
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false);
    }

    private static boolean skipped(long command) {
        return elements(command) == 0 || MemoryUtil.memGetAddress(command + Natives.COMMAND_CALLBACK) != 0;
    }

    private static int first(long command) {
        return MemoryUtil.memGetInt(command + Natives.COMMAND_INDEX_OFFSET);
    }

    private static int elements(long command) {
        return MemoryUtil.memGetInt(command + Natives.COMMAND_ELEMENTS);
    }

    private record Texture(GpuTexture texture, GpuTextureView view) {
    }

    private record Bindings(GpuBufferSlice projection, GpuBufferSlice transforms, GpuTextureView frost) {
    }

    private final class Pass {
        private final RenderPass pass;
        private final int width;
        private final int height;
        private @Nullable GpuTextureView bound;

        private Pass(RenderPass pass, RenderPipeline pipeline, Framebuffer target, Bindings bindings) {
            this.pass = pass;
            this.width = target.textureWidth;
            this.height = target.textureHeight;
            pass.setPipeline(pipeline);
            pass.setUniform("Projection", bindings.projection());
            pass.setUniform("DynamicTransforms", bindings.transforms());
            pass.bindSampler("Sampler1", bindings.frost());
            pass.setVertexBuffer(0, vertexBuffer);
            pass.setIndexBuffer(indexBuffer, indexType);
        }

        private void draw(long command, int globalVertex, int globalIndex, int first, int count, GpuTextureView view) {
            int minX = Math.max(0, Math.round(MemoryUtil.memGetFloat(command) * scale));
            int minY = Math.max(0, Math.round(MemoryUtil.memGetFloat(command + 4) * scale));
            int maxX = Math.min(width, Math.round(MemoryUtil.memGetFloat(command + 8) * scale));
            int maxY = Math.min(height, Math.round(MemoryUtil.memGetFloat(command + 12) * scale));
            if (maxX <= minX || maxY <= minY) return;
            pass.enableScissor(minX, height - maxY, maxX - minX, maxY - minY);
            if (view != bound) {
                pass.bindSampler("Sampler0", view);
                bound = view;
            }
            pass.drawIndexed(globalVertex + MemoryUtil.memGetInt(command + Natives.COMMAND_VERTEX_OFFSET), globalIndex + first, count, 1);
        }
    }
}
