package wtf.uitems.client.feature.module.impl.visual.overlay.impl.potions;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static wtf.uitems.client.Constants.mc;

public final class PotionsElement implements IOverlayElement {

    private static final Font FONT = Font.MIFONT;
    private static final float TITLE_SIZE = 8.6F;
    private static final float TEXT_SIZE = 8.0F;

    private final PotionsSettings settings;
    private final HUDModule overlay;
    private final Animation visibilityAnimation = new Animation(Easing.EASE_OUT_EXPO, 260);
    private final Animation rowsAnimation = new Animation(Easing.EASE_IN_OUT_CUBIC, 320);

    public PotionsElement(final HUDModule module) {
        this.overlay = module;
        this.settings = new PotionsSettings(module);
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        if (mc.player == null) {
            return;
        }

        final List<String> rows = new ArrayList<>();
        final List<RegistryEntry<StatusEffect>> effects = new ArrayList<>(mc.player.getActiveStatusEffects().keySet());
        effects.sort(Comparator.comparingDouble((RegistryEntry<StatusEffect> entry) -> {
            final StatusEffectInstance instance = mc.player.getActiveStatusEffects().get(entry);
            return -Text.width(FONT, formatEffect(instance), TEXT_SIZE);
        }));

        for (RegistryEntry<StatusEffect> entry : effects) {
            final StatusEffectInstance instance = mc.player.getActiveStatusEffects().get(entry);
            if (instance != null) {
                rows.add(formatEffect(instance));
            }
        }

        final Pair<Integer, Integer> colors = ColorUtility.getClientTheme();
        final float x = settings.getScreenPosition().getScaledX();
        final float y = settings.getScreenPosition().getScaledY();

        final String title = convertCase("Potions");
        final float padding = 5F;
        final float lineHeight = 11.0F;
        final float headerHeight = 13F;

        float maxTextWidth = Text.width(FONT, title, TITLE_SIZE);
        for (final String row : rows) {
            maxTextWidth = Math.max(maxTextWidth, Text.width(FONT, row, TEXT_SIZE));
        }

        final float width = Math.max(90F, maxTextWidth + padding * 2F + 2F);
        final float targetRows = rows.size();

        visibilityAnimation.run(targetRows > 0 ? 1F : 0F);
        rowsAnimation.run(targetRows);

        final float visibility = MathHelper.clamp(visibilityAnimation.getValue(), 0F, 1F);
        final float animatedRows = Math.max(0F, rowsAnimation.getValue());
        if (visibility <= 0.01F && targetRows == 0F) {
            settings.getScreenPosition().setWidth(width);
            settings.getScreenPosition().setHeight(0F);
            return;
        }

        final float height = (padding * 2F + headerHeight + animatedRows * lineHeight) * visibility;

        settings.getScreenPosition().setWidth(width);
        settings.getScreenPosition().setHeight(height);

        final float drawX = x + (1F - visibility) * 10F;
        final float drawY = y;
        final float radius = 5F;

        final int mark = Draw.mark(draw);

        overlay.backdrop(draw, drawX, drawY, width, height, radius);

        if (settings.isGlow()) {
            final long now = System.currentTimeMillis();
            final float t = (float) ((now % 4000L) / 4000.0);
            final float angle = t * 360F;
            final int a1 = (int) (90 + 50 * Math.sin(t * Math.PI * 2));
            final int a2 = (int) (70 + 60 * Math.sin((t + 0.25F) * Math.PI * 2));
            final int c1 = ColorUtility.applyOpacity(colors.first, Math.max(0, Math.min(255, a1)));
            final int c2 = ColorUtility.applyOpacity(colors.second, Math.max(0, Math.min(255, a2)));
            Draw.gradient(draw, drawX, drawY, width, height, radius, c1, c2, angle);
            Draw.gradient(draw, drawX, drawY, width, height, radius, c2, c1, angle + 110F);
        }

        overlay.tint(draw, drawX, drawY, width, height, radius);

        final boolean bloom = Effects.bloom(draw);
        if (bloom) {
            final long glow = Effects.beginBloom(draw);
            Draw.rounded(draw, drawX, drawY, width, height, radius, settings.isGlow() ? 0x55FFFFFF : 0x35FFFFFF);
            Draw.outline(draw, drawX, drawY, width, height, radius, 1.15F, ColorUtility.applyOpacity(colors.first, 190));
            Draw.outline(draw, drawX + 0.35F, drawY + 0.35F, width - 0.7F, height - 0.7F, radius, 1.0F, ColorUtility.applyOpacity(colors.second, 170));
            Text.draw(draw, FONT, title, drawX + padding, drawY + padding + 6.5F, TITLE_SIZE, -1);
            Effects.endBloomOnly(draw, glow);
        }

        Text.gradient(draw, FONT, title, drawX + padding, drawY + padding + 6.5F, TITLE_SIZE, colors.first, colors.second, false);

        final float rowStartY = drawY + padding + headerHeight + 6F;
        final float revealHeight = animatedRows * lineHeight + 1F;
        Draw.clip(draw, drawX, rowStartY - 8F, width, Math.max(0F, revealHeight));
        if (bloom) {
            final long glow = Effects.beginBloom(draw);
            renderRows(draw, rows, drawX + padding, rowStartY, lineHeight, false);
            Effects.endBloomOnly(draw, glow);
        }
        renderRows(draw, rows, drawX + padding, rowStartY, lineHeight, true);
        Draw.unclip(draw);

        Draw.fade(draw, mark, visibility);
    }

    private static void renderRows(final ImDrawList draw, final List<String> rows, final float x, final float startY, final float lineHeight, final boolean shadow) {
        float rowY = startY;
        for (final String row : rows) {
            if (shadow) {
                Text.shadow(draw, FONT, row, x, rowY, TEXT_SIZE, -1);
            } else {
                Text.draw(draw, FONT, row, x, rowY, TEXT_SIZE, -1);
            }
            rowY += lineHeight;
        }
    }

    private String formatEffect(final StatusEffectInstance instance) {
        final String duration = instance.isInfinite() ? "**:**" : formatTicks(instance.getDuration());
        final String name = convertCase(I18n.translate(instance.getTranslationKey()));
        final String amp = instance.getAmplifier() > 0 ? " " + (instance.getAmplifier() + 1) : "";
        return name + amp + " §7" + duration;
    }

    private String formatTicks(final int ticks) {
        int i = MathHelper.floor((float) ticks / 20);
        int j = i / 60;
        i %= 60;
        int h = j / 60;
        j %= 60;
        return h > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", h, j, i)
                : String.format(Locale.ROOT, "%d:%02d", j, i);
    }

    private String convertCase(final String text) {
        return settings.isLowercase() ? text.toLowerCase(Locale.ROOT) : text;
    }

    @Override
    public boolean isActive() {
        return !mc.getDebugHud().shouldShowDebugHud() && settings.isEnabled();
    }

    @Override
    public boolean isBloom() {
        return overlay.isBloom();
    }
}
