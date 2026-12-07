package wtf.uitems.client.feature.module.impl.world.breaker;

import imgui.ImDrawList;
import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland.DynamicIslandElement;
import wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland.IslandTrigger;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.duck.ClientPlayerInteractionManagerAccess;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import static wtf.uitems.client.Constants.mc;

public final class BreakerIsland implements IslandTrigger {

    private final BreakerModule parent;

    public BreakerIsland(BreakerModule parent) {
        this.parent = parent;
    }

    private Animation breakProgressAnimation;

    @Override
    public void renderIsland(ImDrawList draw, DrawContext context, float posX, float posY, float width, float height, float progress) {
        if (parent.getCurrentTarget() == null) {
            DynamicIslandElement.removeTrigger(this);
            return;
        }

        final Block block = mc.world.getBlockState(parent.getLastBreaking()).getBlock();

        final int color = ColorUtility.applyOpacity(block.getDefaultMapColor().color, 255);

        Draw.rounded(draw, posX + 5.5f, posY + 4f, 17, 17, 8.25f, ColorUtility.applyOpacity(color, 120));

        MinecraftRenderer.addToQueue(() -> {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(posX + 8.f, posY + 6.5f);
            context.getMatrices().scale(0.75f, 0.75f);
            context.drawItem(mc.player, block.asItem().getDefaultStack(), 0, 0, 0);
            context.getMatrices().popMatrix();
        });

        Draw.rounded(draw, posX + 28, posY + 11.5f, 85, 2.5f, 1.5f, ColorUtility.darker(color, 0.55f));

        final ClientPlayerInteractionManagerAccess access = (ClientPlayerInteractionManagerAccess) mc.interactionManager;
        final float breakProgress = access.opal$currentBreakingProgress();

        final float scaledWidth = (Math.min(breakProgress, 1)) * 85;
        if (this.breakProgressAnimation == null) {
            this.breakProgressAnimation = new Animation(Easing.EASE_OUT_EXPO, 200);
            this.breakProgressAnimation.setValue(scaledWidth);
        } else {
            this.breakProgressAnimation.run(scaledWidth);
        }
        if (breakProgress > 0) {
            Draw.gradient(draw, posX + 28, posY + 11.5f, this.breakProgressAnimation.getValue(), 2.5f, 1.25f, ColorUtility.darker(color, 0.4f), color, 0);
        }

        Text.draw(draw, Font.PRODUCT_SANS_BOLD, (int) (breakProgress * 100) + "%", posX + 28 + 85 + 6, posY + 15, 7, -1);
    }

    public void onDisable() {
        this.breakProgressAnimation = null;
    }

    @Override
    public float getIslandWidth() {
        return 140;
    }

    @Override
    public float getIslandHeight() {
        return 25;
    }

    @Override
    public int getIslandPriority() {
        return 3;
    }

    @Override
    public boolean isIslandVisible() {
        return parent.isEnabled() && parent.getCurrentTarget() != null;
    }
}
