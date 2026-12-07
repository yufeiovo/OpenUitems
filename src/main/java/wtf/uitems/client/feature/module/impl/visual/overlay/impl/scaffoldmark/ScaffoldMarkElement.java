package wtf.uitems.client.feature.module.impl.visual.overlay.impl.scaffoldmark;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.feature.module.impl.world.scaffold.ScaffoldModule;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.player.MoveUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import static wtf.uitems.client.Constants.mc;

public final class ScaffoldMarkElement implements IOverlayElement {

    private final HUDModule module;
    private final Animation progressAnimation = new Animation(Easing.EASE_OUT_EXPO, 250);
    private final Animation openAnimation = new Animation(Easing.EASE_IN_OUT_QUART, 260);

    public ScaffoldMarkElement(HUDModule module) {
        this.module = module;
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, float delta) {
        final ScaffoldModule scaffold = OpalClient.getInstance().getModuleRepository().getModule(ScaffoldModule.class);
        final boolean scaffoldOn = scaffold != null && scaffold.isEnabled();
        final boolean islandOff = !module.isDynamicIslandEnabled();

        final ItemStack main = mc.player.getMainHandStack();
        final ItemStack off = mc.player.getOffHandStack();
        final boolean mainIsBlock = main.getItem() instanceof BlockItem;
        final boolean offIsBlock = off.getItem() instanceof BlockItem;
        final boolean hasBlock = mainIsBlock || offIsBlock;

        final boolean isCardMode = module.getScaffoldMarkStyle().getValue() == HUDModule.ScaffoldMarkStyle.CARD;
        final boolean shouldShow = scaffoldOn && islandOff && hasBlock && isCardMode;
        final int stackSize = (mainIsBlock ? main.getCount() : 0) + (offIsBlock ? off.getCount() : 0);

        if (shouldShow) {
            openAnimation.run(1f);
            renderCard(draw, stackSize);
            return;
        }

        openAnimation.run(0f);
        if (isCardMode) {
            if (openAnimation.getValue() > 0.001f) {
                renderCard(draw, stackSize);
            }
            return;
        }

        if (!hasBlock) {
            return;
        }

        final ItemStack handStack = mainIsBlock ? main : off;
        final String stackText = String.valueOf(handStack.getCount());
        final String suffixText = " blocks";
        final Font font = Font.PRODUCT_SANS_MEDIUM;
        final float textSize = 8.5f;
        final float stackWidth = Text.width(font, stackText, textSize);
        final float suffixWidth = Text.width(font, suffixText, textSize);

        final float height = 22;
        final float width = 32 + stackWidth + suffixWidth + 12;
        final float x = (mc.getWindow().getScaledWidth() - width) / 2f;
        final float y = (mc.getWindow().getScaledHeight() / 2f) + 25;

        final int blockColor = ColorUtility.applyOpacity(((BlockItem) handStack.getItem()).getBlock().getDefaultMapColor().color, 255);

        progressAnimation.run(Math.min(handStack.getCount(), 64) / 64f);

        final float borderThickness = 1.8f;
        final float progress = progressAnimation.getValue();
        final float textX = x + height + 2;
        final float textY = y + height / 2f + textSize / 2f - 1.5f;

        if (Effects.bloom(draw)) {
            final long glow = Effects.beginBloom(draw);
            progressOutline(draw, x, y, width, height, borderThickness, progress, blockColor);
            Text.draw(draw, font, stackText, textX, textY, textSize, blockColor);
            Effects.endBloomOnly(draw, glow);
        }

        Draw.rounded(draw, x, y, width, height, height / 2f, 0x90000000);
        Draw.outline(draw, x + borderThickness / 2f, y + borderThickness / 2f, width - borderThickness, height - borderThickness,
                (height - borderThickness) / 2f, borderThickness, 0x30FFFFFF);
        progressOutline(draw, x, y, width, height, borderThickness, progress, blockColor);

        final float circleX = x + height / 2f + 1;
        final float circleY = y + height / 2f;
        final float iconSize = 12;
        final float iconX = circleX - iconSize / 2f;
        final float iconY = circleY - iconSize / 2f;

        MinecraftRenderer.addToQueue(() -> {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(iconX, iconY);
            context.getMatrices().scale(iconSize / 16f, iconSize / 16f);
            context.drawItem(mc.player, handStack, 0, 0, 0);
            context.getMatrices().popMatrix();
        });

        Text.draw(draw, font, stackText, textX, textY, textSize, blockColor);
        Text.draw(draw, font, suffixText, textX + stackWidth, textY, textSize, -1);
    }

    private static void progressOutline(final ImDrawList draw, final float x, final float y, final float width, final float height,
                                        final float thickness, final float progress, final int color) {
        if (progress <= 0) {
            return;
        }
        Draw.clip(draw, x - thickness, y - thickness, width * progress + thickness, height + thickness * 2);
        Draw.outline(draw, x + thickness / 2f, y + thickness / 2f, width - thickness, height - thickness, (height - thickness) / 2f, thickness, color);
        Draw.unclip(draw);
    }

    private static void shimmer(final ImDrawList draw, final Font font, final String title, final float x, final float y, final float size,
                                final float center, final float stripe, final int from, final int to) {
        float accX = 0f;
        for (int i = 0; i < title.length(); i++) {
            final String ch = title.substring(i, i + 1);
            final float cw = Text.width(font, ch, size);
            final float cx = x + accX;
            final float weight = 1f - Math.min(1f, Math.abs(cx + cw * 0.5f - center) / (stripe * 0.5f));
            if (weight > 0f) {
                Text.gradient(draw, font, ch, cx, y, size, ColorUtility.applyOpacity(from, weight), ColorUtility.applyOpacity(to, weight), false);
            }
            accX += cw;
        }
    }

    private void renderCard(ImDrawList draw, int totalBlocks) {
        final Font titleFont = Font.PRODUCT_SANS_BOLD;
        final Font subFont = Font.PRODUCT_SANS_MEDIUM;

        final String title = "scaffold";
        final String sub = totalBlocks + " blocks left | " + MoveUtility.getBlocksPerSecond() + "m/s";
        final float titleSize = 8.0f;
        final float subSize = 6.0f;

        final float paddingX = 8f;
        final float paddingY = 7f;
        final float barHeight = 3.2f;
        final float spacing = 2.5f;

        final float open = openAnimation.getValue();
        if (open <= 0.001f) {
            return;
        }

        final float textWidth = Math.max(Text.width(titleFont, title, titleSize), Text.width(subFont, sub, subSize));
        final float width = Math.max(98, paddingX * 2 + textWidth);
        final float height = paddingY * 2 + titleSize + spacing + subSize + spacing + barHeight;
        final float x = (mc.getWindow().getScaledWidth() - width) / 2f;
        final float y = (mc.getWindow().getScaledHeight() / 2f) + 25;
        final float radius = 6.0f;

        progressAnimation.run(Math.min(totalBlocks, 64) / 64f);

        final var theme = ColorUtility.getClientTheme();
        final int c1 = ColorUtility.interpolateColorsBackAndForth(10, 0, theme.first, theme.second);
        final int c2 = ColorUtility.interpolateColorsBackAndForth(10, 120, theme.first, theme.second);

        final float titleX = x + paddingX;
        final float titleY = y + paddingY + titleSize;
        final float subY = titleY + spacing + subSize;
        final float barX = x + paddingX;
        final float barY = subY + spacing + 1;
        final float barWidth = width - paddingX * 2;
        final float titleWidth = Text.width(titleFont, title, titleSize);

        final long shimmerNow = System.currentTimeMillis();
        final float shimmerDuration = 1800f;
        final float shimmerCycle = shimmerDuration + 700f;
        final float shimmerPhase = (shimmerNow % (long) shimmerCycle) / shimmerCycle;
        final boolean shimmerVisible = shimmerPhase < (shimmerDuration / shimmerCycle);
        final float shimmerProgress = shimmerVisible ? shimmerPhase / (shimmerDuration / shimmerCycle) : 0f;
        final float stripeWidth = Math.max(10f, titleWidth * 0.25f);
        final float stripeCenter = (titleX - stripeWidth * 0.5f) + (titleWidth + stripeWidth) * shimmerProgress;
        final int shine1 = ColorUtility.applyOpacity(ColorUtility.brighter(c1, 0.35f), 0.95f);
        final int shine2 = ColorUtility.applyOpacity(ColorUtility.brighter(c2, 0.35f), 0.95f);

        final float scissorW = width * Math.min(1f, Math.max(0f, open));
        final float scissorX = x + width * 0.5f - scissorW * 0.5f;
        final boolean fullyOpen = open >= 0.999f;

        final float progress = progressAnimation.getValue();

        Effects.blur(draw, x, y, x + width, y + height, radius, 0, module.getBlurSampleOpacity());

        if (!fullyOpen) {
            Draw.clip(draw, scissorX, y, scissorW, height);
        }

        if (Effects.bloom(draw)) {
            final long glow = Effects.beginBloom(draw);
            final float spread = 3.5f;
            Draw.gradient(draw, x - spread, y - spread, width + spread * 2, height + spread * 2, radius + spread,
                    ColorUtility.applyOpacity(c1, 0.14f * open), ColorUtility.applyOpacity(c2, 0.14f * open), 0f);
            Text.gradient(draw, titleFont, title, titleX, titleY, titleSize, c1, c2, false);
            if (shimmerVisible) {
                shimmer(draw, titleFont, title, titleX, titleY, titleSize, stripeCenter, stripeWidth, shine1, shine2);
            }
            if (progress > 0) {
                Draw.gradient(draw, barX, barY, barWidth * progress, barHeight, barHeight / 2f, c1, c2, 0f);
            }
            Effects.endBloomOnly(draw, glow);
        }

        module.tint(draw, x, y, width, height, radius);

        Text.draw(draw, titleFont, title, titleX, titleY, titleSize, -1);
        if (shimmerVisible) {
            shimmer(draw, titleFont, title, titleX, titleY, titleSize, stripeCenter, stripeWidth, shine1, shine2);
        }
        Text.draw(draw, subFont, sub, titleX, subY, subSize, ColorUtility.applyOpacity(-1, 0.8f));

        Draw.rounded(draw, barX, barY, barWidth, barHeight, barHeight / 2f, ColorUtility.applyOpacity(-1, 0.15f * open));
        if (progress > 0) {
            Draw.gradient(draw, barX, barY, barWidth * progress, barHeight, barHeight / 2f, c1, c2, 0f);
        }

        if (!fullyOpen) {
            Draw.unclip(draw);
        }
    }

    @Override
    public void onDisable() {
        progressAnimation.setValue(0);
        openAnimation.setValue(0);
    }

    @Override
    public boolean isActive() {
        if (mc.player == null || mc.world == null) return false;
        final ScaffoldModule scaffold = OpalClient.getInstance().getModuleRepository().getModule(ScaffoldModule.class);
        final boolean show = scaffold != null && scaffold.isEnabled() && !module.isDynamicIslandEnabled();
        if (!show) {
            openAnimation.run(0f);
            return openAnimation.getValue() > 0.001f;
        }
        return true;
    }
}
