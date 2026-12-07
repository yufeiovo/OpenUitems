package wtf.uitems.client.renderer.post;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.OptionalInt;
import java.util.function.Consumer;

public final class PostProcessor {
    private static final RenderPipeline DOWN = pipeline("post_down", "post_down", null, null);
    private static final RenderPipeline DOWN_OPAQUE = pipeline("post_down_opaque", "post_down", "OPAQUE", null);
    private static final RenderPipeline GAUSS = pipeline("post_gauss", "post_gauss", null, null);
    private static final RenderPipeline COMPOSITE = pipeline("post_composite", "post_composite", null,
            new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA));
    private static final int CONFIG_SIZE = new Std140SizeCalculator().putVec4().get();
    private static final int IDLE_FRAMES = 600;

    private final Target blurLow = new Target("uitems blur");
    private final Target blurSwap = new Target("uitems blur swap");
    private final Target mask = new Target("uitems bloom mask");
    private final Target glowLow = new Target("uitems bloom");
    private final Target glowSwap = new Target("uitems bloom swap");
    private @Nullable DynamicUniformStorage<Config> configs;
    private int configFrame = -1;
    private @Nullable Area snapshot;
    private @Nullable Kernel snapshotKernel;
    private int snapshotFrame = -1;
    private int snapshotWidth;
    private int snapshotHeight;
    private float frostX;
    private float frostY;
    private int blurUsed;
    private int bloomUsed;

    public void capture(CommandEncoder encoder, Framebuffer main, Area area, float margin, int radius, int frame) {
        int width = main.textureWidth;
        int height = main.textureHeight;
        Kernel kernel = Kernel.blur(radius);
        Area source = kernel.regions(area.expand(margin, margin, width, height), width, height).source();
        if (source.isEmpty()) return;
        begin(frame);
        blurUsed = frame;
        downsample(encoder, main, blurLow.ensure(kernel.size(width), kernel.size(height)), source, kernel);
        snapshot = source;
        snapshotKernel = kernel;
        snapshotFrame = frame;
        snapshotWidth = width;
        snapshotHeight = height;
    }

    public @Nullable GpuTextureView blur(CommandEncoder encoder, Framebuffer main, Area area, int radius, int frame) {
        int width = main.textureWidth;
        int height = main.textureHeight;
        Kernel kernel = Kernel.blur(radius);
        Kernel.Regions regions = kernel.regions(area, width, height);
        if (regions.vertical().isEmpty()) return null;
        begin(frame);
        blurUsed = frame;
        Framebuffer low = blurLow.ensure(kernel.size(width), kernel.size(height));
        Area captured = snapshot;
        boolean reuse = captured != null && snapshotFrame == frame && kernel.equals(snapshotKernel)
                && snapshotWidth == width && snapshotHeight == height && captured.contains(regions.source());
        snapshot = null;
        if (!reuse) downsample(encoder, main, low, regions.source(), kernel);
        Framebuffer swap = blurSwap.ensure(low.textureWidth, low.textureHeight);
        gauss(encoder, low, swap, regions.horizontal(), kernel, true, height);
        gauss(encoder, swap, low, regions.vertical(), kernel, false, height);
        frostX = 1.0F / (kernel.factor() * low.textureWidth);
        frostY = 1.0F / (kernel.factor() * low.textureHeight);
        return view(low);
    }

    public float frostX() {
        return frostX;
    }

    public float frostY() {
        return frostY;
    }

    public void bloom(CommandEncoder encoder, Framebuffer main, Area area, int radius, int frame, Consumer<RenderPass> shapes) {
        int width = main.textureWidth;
        int height = main.textureHeight;
        Kernel kernel = Kernel.glow(radius);
        Area composite = area.expand(kernel.reach(), kernel.reach(), width, height);
        if (composite.isEmpty()) return;
        Kernel.Regions regions = kernel.regions(composite, width, height);
        begin(frame);
        bloomUsed = frame;
        Framebuffer shape = mask.ensure(width, height);
        try (RenderPass pass = encoder.createRenderPass(() -> "uitems bloom mask", view(shape), OptionalInt.of(0))) {
            shapes.accept(pass);
        }
        Framebuffer low = glowLow.ensure(kernel.size(width), kernel.size(height));
        Framebuffer swap = glowSwap.ensure(low.textureWidth, low.textureHeight);
        GpuBufferSlice down = config(1.0F / width, 1.0F / height, kernel.factor() / 2, kernel.factor());
        draw(encoder, DOWN, low, view(shape), down, regions.source(), height, kernel.factor());
        gauss(encoder, low, swap, regions.horizontal(), kernel, true, height);
        gauss(encoder, swap, low, regions.vertical(), kernel, false, height);
        GpuBufferSlice up = config(1.0F / (kernel.factor() * low.textureWidth), 1.0F / (kernel.factor() * low.textureHeight), 0, 0);
        draw(encoder, COMPOSITE, main, view(low), up, composite, height, 1);
    }

    public void idle(int frame) {
        if (frame - blurUsed > IDLE_FRAMES) {
            blurLow.close();
            blurSwap.close();
            snapshot = null;
        }
        if (frame - bloomUsed > IDLE_FRAMES) {
            mask.close();
            glowLow.close();
            glowSwap.close();
        }
        if (frame - Math.max(blurUsed, bloomUsed) > IDLE_FRAMES && configs != null) {
            configs.close();
            configs = null;
            configFrame = -1;
        }
    }

    public void close() {
        blurLow.close();
        blurSwap.close();
        mask.close();
        glowLow.close();
        glowSwap.close();
        if (configs != null) configs.close();
        configs = null;
        configFrame = -1;
        snapshot = null;
    }

    private void begin(int frame) {
        if (configFrame == frame) return;
        configFrame = frame;
        if (configs != null) configs.clear();
    }

    private void downsample(CommandEncoder encoder, Framebuffer main, Framebuffer low, Area region, Kernel kernel) {
        GpuBufferSlice config = config(1.0F / main.textureWidth, 1.0F / main.textureHeight, kernel.factor() / 2, kernel.factor());
        main.getColorAttachment().setTextureFilter(FilterMode.LINEAR, false);
        try {
            draw(encoder, DOWN_OPAQUE, low, view(main), config, region, main.textureHeight, kernel.factor());
        } finally {
            main.getColorAttachment().setTextureFilter(main.filterMode, false);
        }
    }

    private void gauss(CommandEncoder encoder, Framebuffer in, Framebuffer out, Area region, Kernel kernel, boolean horizontal, int screenHeight) {
        GpuBufferSlice config = horizontal
                ? config(1.0F / in.textureWidth, 0, kernel.sigma(), kernel.radius())
                : config(0, 1.0F / in.textureHeight, kernel.sigma(), kernel.radius());
        draw(encoder, GAUSS, out, view(in), config, region, screenHeight, kernel.factor());
    }

    private static void draw(CommandEncoder encoder, RenderPipeline pipeline, Framebuffer out, GpuTextureView in, GpuBufferSlice config,
                             Area region, int screenHeight, int factor) {
        try (RenderPass pass = encoder.createRenderPass(() -> "uitems post", view(out), OptionalInt.empty())) {
            if (!region.scissor(pass, screenHeight, factor, out.textureWidth, out.textureHeight)) return;
            pass.setPipeline(pipeline);
            pass.setUniform("PostConfig", config);
            pass.bindSampler("InSampler", in);
            pass.draw(0, 3);
        }
    }

    private GpuBufferSlice config(float x, float y, float z, float w) {
        DynamicUniformStorage<Config> storage = configs;
        if (storage == null) {
            storage = new DynamicUniformStorage<>("uitems post config", CONFIG_SIZE, 16);
            configs = storage;
        }
        return storage.write(new Config(x, y, z, w));
    }

    private static GpuTextureView view(Framebuffer target) {
        GpuTextureView view = target.getColorAttachmentView();
        if (view == null) throw new IllegalStateException("Render target has no color texture");
        return view;
    }

    private static RenderPipeline pipeline(String name, String shader, @Nullable String define, @Nullable BlendFunction blend) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.of("uitems", "pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.of("uitems", "core/" + shader))
                .withUniform("PostConfig", UniformType.UNIFORM_BUFFER)
                .withSampler("InSampler")
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false);
        if (define != null) builder.withShaderDefine(define);
        if (blend != null) builder.withBlend(blend);
        else builder.withoutBlend();
        return RenderPipelines.register(builder.build());
    }

    private record Config(float x, float y, float z, float w) implements DynamicUniformStorage.Uploadable {
        @Override
        public void write(ByteBuffer data) {
            Std140Builder.intoBuffer(data).putVec4(x, y, z, w);
        }
    }
}
