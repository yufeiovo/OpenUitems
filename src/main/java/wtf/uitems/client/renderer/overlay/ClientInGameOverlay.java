package wtf.uitems.client.renderer.overlay;

import imgui.ImDrawList;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.renderer.imgui.Colors;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.ImGuiManager;
import wtf.uitems.event.EventDispatcher;
import wtf.uitems.event.impl.render.RenderScreenEvent;

import static wtf.uitems.client.Constants.mc;

public class ClientInGameOverlay {
    @Setter @Getter
    private static float sbRectX, sbRectY, sbRectWidth, sbRectHeight;

    public static void resetScoreboardRectDimensions() {
        sbRectX = 0;
        sbRectY = 0;
        sbRectWidth = 0;
        sbRectHeight = 0;
    }

    public static void render(final float tickDelta, DrawContext context) {
        final HUDModule overlayModule = OpalClient.getInstance().getModuleRepository().getModule(HUDModule.class);
        if (!overlayModule.hasOverlayContent()) {
            return;
        }

        final Window window = mc.getWindow();
        final double mouseX = mc.mouse.getX() * ((double) window.getScaledWidth() / window.getWidth());
        final double mouseY = mc.mouse.getY() * ((double) window.getScaledHeight() / window.getHeight());

        renderScoreboardRect();
        EventDispatcher.dispatch(new RenderScreenEvent(context, tickDelta, mouseX, mouseY));
    }

    private static void renderScoreboardRect() {
        if (sbRectWidth == 0 || sbRectHeight == 0) {
            return;
        }
        final ImDrawList draw = ImGuiManager.under();
        if (draw == null) {
            return;
        }
        final float maxX = sbRectX + sbRectWidth;
        final float maxY = sbRectY + sbRectHeight;
        Effects.shadow(draw, sbRectX, sbRectY, maxX, maxY, 1.5F, 0xBF000000);
        Effects.blur(draw, sbRectX, sbRectY, maxX, maxY, 1.5F);
        draw.addRectFilled(sbRectX, sbRectY, maxX, maxY, Colors.im(mc.options.getTextBackgroundColor(0.4F)), 1.5F);
    }
}
