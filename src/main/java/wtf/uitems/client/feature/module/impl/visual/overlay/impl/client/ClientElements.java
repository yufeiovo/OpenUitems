package wtf.uitems.client.feature.module.impl.visual.overlay.impl.client;

import com.google.common.util.concurrent.AtomicDouble;
import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.util.Window;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.feature.module.property.impl.bool.MultipleBooleanProperty;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.player.MoveUtility;
import wtf.uitems.utility.render.ColorUtility;

import java.util.Locale;

import static wtf.uitems.client.Constants.mc;

public final class ClientElements implements IOverlayElement {

    private static final Font FONT = Font.MIFONT;
    private static final float FONT_SIZE = 8.F;

    private final ClientElementSettings settings;

    public ClientElements(final HUDModule module) {
        this.settings = new ClientElementSettings(module);
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        if (mc.player == null) {
            return;
        }

        final Pair<Integer, Integer> colors = ColorUtility.getClientTheme();
        final MultipleBooleanProperty options = this.settings.getOptions();
        final float scale = this.settings.getScale();
        final float fontHeight = Text.height(FONT, FONT_SIZE);

        final Window window = mc.getWindow();
        final float scaledWidth = window.getScaledWidth();
        final float scaledHeight = window.getScaledHeight();

        {
            final float x = 2;
            final int mark = Draw.mark(draw);
            float y = scaledHeight - 3;

            if (options.getProperty("XYZ").getValue()) {
                final Vec3d pos = mc.player.getEntityPos();
                line(draw, convertCase("XYZ "), String.format("%.0f %.0f %.0f", pos.x, pos.y, pos.z), x, y, colors);
                y -= fontHeight;
            }

            if (options.getProperty("BPS").getValue()) {
                line(draw, convertCase("BPS "), String.valueOf(MoveUtility.getBlocksPerSecond()), x, y, colors);
                y -= fontHeight;
            }

            if (options.getProperty("FPS").getValue()) {
                line(draw, convertCase("FPS "), String.valueOf(mc.getCurrentFps()), x, y, colors);
            }
            Draw.zoom(draw, mark, x, scaledHeight - 3, scale);
        }

        // Bottom right
        {
            final float x = scaledWidth - 2;
            final AtomicDouble y = new AtomicDouble(scaledHeight - 3);

            if (options.getProperty("Status effects").getValue()) {
                final int kx = ColorHelper.getWhite(1);

                mc.player.getActiveStatusEffects()
                        .entrySet()
                        .stream()
                        .sorted((a, b) -> Float.compare(
                                -Text.width(FONT, getStatusEffectString(a.getValue()), FONT_SIZE),
                                -Text.width(FONT, getStatusEffectString(b.getValue()), FONT_SIZE)
                        ))
                        .forEach((entry) -> {
                            final RegistryEntry<StatusEffect> registryEntry = entry.getKey();
                            final StatusEffect effect = registryEntry.value();
                            final StatusEffectInstance instance = entry.getValue();

                            final String text = getStatusEffectString(instance);
                            final int textWidth = (int) Text.width(FONT, text, FONT_SIZE);

                            final int effectColor = ColorUtility.applyOpacity(effect.getColor(), 255);
                            final float effectY = (float) y.getAndAdd(-(fontHeight + 0.5F));

                            Text.shadow(draw, FONT, text, x - textWidth - 1, effectY, FONT_SIZE, effectColor);

                            MinecraftRenderer.addToQueue(() -> {
                                final Identifier identifier = InGameHud.getEffectTexture(registryEntry);

                                // GlStateManager._enableBlend();
                                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, identifier, (int) (x - textWidth - 12), (int) effectY - 7, 9, 9, kx);
                                // GlStateManager._disableBlend();
                            });
                        });
            }
        }
    }

    private static void line(final ImDrawList draw, final String prefix, final String value, final float x, final float y, final Pair<Integer, Integer> colors) {
        final float prefixWidth = Text.width(FONT, prefix, FONT_SIZE);
        Text.gradient(draw, FONT, prefix, x, y, FONT_SIZE, colors.first, colors.second, true);
        Text.shadow(draw, FONT, value, prefixWidth + 2, y, FONT_SIZE, -1);
    }

    private String getStatusEffectString(final StatusEffectInstance instance) {
        final String duration = instance.isInfinite()
                ? "**:**"
                : formatTicks(instance.getDuration());

        return convertCase(I18n.translate(instance.getTranslationKey()))
                + (instance.getAmplifier() > 0 ? " " + (instance.getAmplifier() + 1) : "")
                + " §7" + duration;
    }

    private String formatTicks(int ticks) {
        int i = MathHelper.floor((float) ticks / 20);
        int j = i / 60;
        i %= 60;
        int k = j / 60;
        j %= 60;
        return k > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", k, j, i)
                : String.format(Locale.ROOT, "%d:%02d", j, i);
    }

    private String convertCase(final String text) {
        return this.settings.isLowercase() ? text.toLowerCase() : text;
    }

    @Override
    public boolean isActive() {
        return !mc.getDebugHud().shouldShowDebugHud();
    }

    @Override
    public boolean isBloom() {
        return false;
    }
}
