package wtf.uitems.client.screen.click;

import imgui.ImDrawList;
import lombok.Getter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.ImGuiManager;

public abstract class AbstractClickGui extends Screen {
    @Getter
    public static boolean selectingBind, typingString;

    protected AbstractClickGui() {
        super(Text.empty());
    }

    @Override
    public final void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        final ImDrawList draw = ImGuiManager.over();
        if (draw == null) {
            return;
        }
        if (Effects.bloom(draw)) {
            final long glow = Effects.beginBloom(draw);
            doRender(draw, context, -1, -1, deltaTicks);
            Effects.endBloomOnly(draw, glow);
        }
        doRender(draw, context, mouseX, mouseY, deltaTicks);
    }

    @Override
    public final void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {}

    public abstract void doRender(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta);
}
