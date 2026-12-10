package wtf.uitems.client.feature.module.impl.world.scaffold;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.player.MoveUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import static wtf.uitems.client.Constants.mc;

public final class ScaffoldIsland {

    private final ScaffoldModule parent;

    public ScaffoldIsland(ScaffoldModule parent) {
        this.parent = parent;
    }

    private float width;

    private Animation blockCounterAnimation;

    public void render(ImDrawList draw, DrawContext context, float posX, float posY) {
        final Font titleFont = Font.PRODUCT_SANS_BOLD;
        final Font footerFont = Font.PRODUCT_SANS_MEDIUM;

        final float titleTextSize = 8;
        final float secondaryTextSize = 6;

        final ItemStack handStack = mc.player.getMainHandStack().getItem() instanceof BlockItem ?
                mc.player.getMainHandStack() : mc.player.getOffHandStack();
        final boolean isBlock = handStack.getItem() instanceof BlockItem;

        final int stackSize = isBlock ? handStack.getCount() : 0;
        final String stackText = stackSize + " ";
        final String postStackText = "block" + (stackSize != 1 ? "s" : "");
        final String bpsText = MoveUtility.getBlocksPerSecond() + " b/s";

        final float stackWidth = Text.width(titleFont, stackText, titleTextSize);
        width = 130 + Math.max(stackWidth + Text.width(footerFont, postStackText, titleTextSize), Text.width(footerFont, bpsText, secondaryTextSize));

        int color = -1;
        if (isBlock) {
            color = ColorUtility.applyOpacity(((BlockItem) handStack.getItem()).getBlock().getDefaultMapColor().color, 255);
        }

        Draw.rounded(draw, posX + 5.5f, posY + 4f, 17, 17, 8.25f, ColorUtility.applyOpacity(color, 120));

        if (isBlock) {
            MinecraftRenderer.addToQueue(() -> {
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(posX + 8.f, posY + 6.5f);
                context.getMatrices().scale(0.75f, 0.75f);
                context.drawItem(mc.player, handStack, 0, 0, 0);
                context.getMatrices().popMatrix();
            });
        }

        Draw.rounded(draw, posX + 28, posY + 11.5f, 85, 2.5f, 1.5f, ColorUtility.darker(color, 0.55f));

        final float scaledWidth = (Math.min(stackSize, 64) / 64f) * 85;
        if (this.blockCounterAnimation == null) {
            this.blockCounterAnimation = new Animation(Easing.EASE_OUT_EXPO, 200);
            this.blockCounterAnimation.setValue(scaledWidth);
        } else {
            this.blockCounterAnimation.run(scaledWidth);
        }
        if (stackSize > 0) {
            Draw.gradient(draw, posX + 28, posY + 11.5f, this.blockCounterAnimation.getValue(), 2.5f, 1.25f, ColorUtility.darker(color, 0.4f), color, 0);
        }

        Text.draw(draw, titleFont, stackText, posX + 28 + 85 + 7, posY + 12, titleTextSize, color);
        Text.draw(draw, footerFont, postStackText, posX + 28 + 85 + 7 + stackWidth, posY + 12, titleTextSize, -1);

        Text.draw(draw, footerFont, bpsText, posX + 28 + 85 + 7, posY + 12 + titleTextSize - 1, secondaryTextSize, ColorUtility.MUTED_COLOR);
    }

    public void onDisable() {
        this.blockCounterAnimation = null;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return 25;
    }
}
