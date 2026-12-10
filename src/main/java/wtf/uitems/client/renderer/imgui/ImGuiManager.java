package wtf.uitems.client.renderer.imgui;

import imgui.ImDrawData;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.flag.ImGuiBackendFlags;
import imgui.flag.ImGuiWindowFlags;
import net.minecraft.client.gl.Framebuffer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static wtf.uitems.client.Constants.mc;

public final class ImGuiManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("uitems/imgui");
    private static final int LAYER_FLAGS = ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoBackground
            | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoFocusOnAppearing | ImGuiWindowFlags.NoBringToFrontOnFocus | ImGuiWindowFlags.NoNav;

    private static @Nullable ImGuiRenderer renderer;
    private static @Nullable ImDrawList under;
    private static @Nullable ImDrawList over;
    private static boolean failed;
    private static boolean renderFailed;
    private static boolean building;
    private static boolean pending;
    private static boolean verified;
    private static float scale = 1;
    private static float tessellated;
    private static long lastTime;
    private static int frame;

    private ImGuiManager() {
    }

    public static @Nullable ImDrawList under() {
        return begin() ? under : null;
    }

    public static @Nullable ImDrawList over() {
        return begin() ? over : null;
    }

    public static float scale() {
        return scale;
    }

    static float guiScale() {
        return (float) mc.getWindow().getScaleFactor();
    }

    public static float width() {
        return mc.getWindow().getScaledWidth();
    }

    public static float height() {
        return mc.getWindow().getScaledHeight();
    }

    public static void capture() {
        if (!ready()) return;
        ImGuiRenderer current = renderer;
        if (current == null) return;
        try {
            current.capture(frame);
        } catch (RuntimeException exception) {
            drawFailed(exception);
        }
    }

    public static void flushUnder() {
        pending = false;
        if (!building) return;
        building = false;
        ImDrawData data;
        try {
            ImGui.render();
            data = ImGui.getDrawData();
            if (!verified && Natives.totalVertices(data) > 0) {
                if (!Natives.matchesDrawData(data)) throw new IllegalStateException("Unexpected ImDrawData layout");
                verified = true;
            }
        } catch (RuntimeException exception) {
            fail(exception);
            return;
        }
        ImGuiRenderer current = renderer;
        ImDrawList layer = under;
        if (current == null || layer == null) return;
        try {
            if (!current.prepare(data, scale, frame)) return;
            pending = true;
            current.draw(layer.ptr);
        } catch (RuntimeException exception) {
            drawFailed(exception);
        }
    }

    public static void flushOver() {
        frame++;
        if (!pending) return;
        pending = false;
        ImGuiRenderer current = renderer;
        ImDrawList layer = over;
        if (current == null || layer == null) return;
        try {
            current.draw(layer.ptr);
        } catch (RuntimeException exception) {
            drawFailed(exception);
        }
    }

    static boolean ready() {
        if (failed) return false;
        if (renderer != null) return true;
        try {
            init();
            return true;
        } catch (RuntimeException exception) {
            fail(exception);
            return false;
        }
    }

    private static boolean begin() {
        if (failed) return false;
        if (building) return true;
        if (!ready()) return false;
        try {
            Framebuffer target = mc.getFramebuffer();
            scale = guiScale();
            if (scale != tessellated) {
                tessellated = scale;
                ImGui.getStyle().setCircleTessellationMaxError(0.25F / scale);
            }
            ImGuiIO io = ImGui.getIO();
            io.setDisplaySize(target.textureWidth / scale, target.textureHeight / scale);
            io.setDisplayFramebufferScale(1, 1);
            long now = System.nanoTime();
            io.setDeltaTime(lastTime == 0 ? 1.0F / 60.0F : Math.max((now - lastTime) / 1.0e9F, 1.0e-6F));
            lastTime = now;
            ImGui.newFrame();
            under = layer("##under", io);
            over = layer("##over", io);
            Effects.beginFrame();
            building = true;
            return true;
        } catch (RuntimeException exception) {
            fail(exception);
            return false;
        }
    }

    private static ImDrawList layer(String name, ImGuiIO io) {
        ImGui.setNextWindowPos(0, 0);
        ImGui.setNextWindowSize(io.getDisplaySizeX(), io.getDisplaySizeY());
        ImGui.begin(name, LAYER_FLAGS);
        ImDrawList list = new ImDrawList(ImGui.getWindowDrawList().ptr);
        ImGui.end();
        if (Natives.fringe(list) == 1.0F) Natives.fringe(list, 1.0F / scale);
        return list;
    }

    private static void init() {
        ImGui.createContext();
        ImGuiIO io = ImGui.getIO();
        io.setIniFilename(null);
        io.setConfigErrorRecoveryEnableAssert(false);
        io.addBackendFlags(ImGuiBackendFlags.RendererHasTextures | ImGuiBackendFlags.RendererHasVtxOffset);
        Font.load(io.getFonts());
        renderer = new ImGuiRenderer();
    }

    private static void drawFailed(RuntimeException exception) {
        if (!renderFailed) LOGGER.error("ImGui could not draw a frame", exception);
        renderFailed = true;
    }

    private static void fail(RuntimeException exception) {
        failed = true;
        building = false;
        pending = false;
        LOGGER.error("ImGui stopped after an error", exception);
    }
}
