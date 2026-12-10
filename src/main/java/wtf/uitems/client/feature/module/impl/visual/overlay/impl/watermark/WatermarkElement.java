package wtf.uitems.client.feature.module.impl.visual.overlay.impl.watermark;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.ReleaseInfo;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.render.ColorUtility;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import static wtf.uitems.client.Constants.mc;

public final class WatermarkElement implements IOverlayElement {

    private static final Font FONT = Font.MIFONT;
    private static final Font TENACITY_FONT = Font.TENACITY_BOLD;
    private static final Font TENACITY_SMALL_FONT = Font.PRODUCT_SANS_REGULAR;
    private static final float FONT_SIZE = 9.5F;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final WatermarkSettings settings;
    private final HUDModule overlay;
    private float lastYaw = 0;
    private boolean firstRender = true;

    public WatermarkElement(final HUDModule module) {
        this.overlay = module;
        this.settings = new WatermarkSettings(module);
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        final Pair<Integer, Integer> colors = ColorUtility.getClientTheme();
        final WatermarkSettings.WatermarkMode mode = this.settings.getMode();

        if (mode == WatermarkSettings.WatermarkMode.TENACITY) {
            renderTenacityWatermark(draw, colors);
        } else if (mode == WatermarkSettings.WatermarkMode.CLASSIC) {
            final String text = String.format("%s (%s) (%s)", ReleaseInfo.NAME, mc.getCurrentFps(), LocalTime.now().format(TIME_FORMATTER));
            final float scale = this.settings.getScale();
            final var screenPosition = this.settings.getScreenPosition();
            final float width = Text.width(FONT, text, FONT_SIZE);
            final float height = FONT_SIZE + 4;
            screenPosition.setWidth(width * scale);
            screenPosition.setHeight(height * scale);
            final float x = screenPosition.getScaledX();
            final float y = screenPosition.getScaledY();
            final int mark = Draw.mark(draw);
            if (Effects.bloom(draw)) {
                final long glow = Effects.beginBloom(draw);
                Text.gradient(draw, FONT, text, x, y, FONT_SIZE, colors.first, colors.second, false);
                Effects.endBloomOnly(draw, glow);
            }
            Text.gradient(draw, FONT, text, x, y, FONT_SIZE, colors.first, colors.second, true);
            Draw.zoom(draw, mark, x, y, scale);
        } else {
            renderNewWatermark(draw, colors, mode);
        }
    }

    private void renderTenacityWatermark(final ImDrawList draw, final Pair<Integer, Integer> colors) {
        final boolean lowercase = overlay.getToggledModules().getSettings().isLowercase();
        final String baseName = ReleaseInfo.NAME;
        final String name = lowercase
                ? Character.toLowerCase(baseName.charAt(0)) + baseName.substring(1)
                : Character.toUpperCase(baseName.charAt(0)) + baseName.substring(1);
        final String versionText = ReleaseInfo.VERSION + "(" + formatChannelName(ReleaseInfo.CHANNEL) + ")";

        final float scale = this.settings.getScale();
        final float nameSize = 21F;
        final float versionSize = 8.5F;
        final float paddingX = 8F;
        final float paddingTop = 4F;
        final float width = Text.width(TENACITY_FONT, name, nameSize) + 40F;
        final float height = nameSize + 8F;

        final var screenPosition = this.settings.getScreenPosition();
        screenPosition.setWidth(width * scale);
        screenPosition.setHeight(height * scale);

        final float x = screenPosition.getScaledX();
        final float y = screenPosition.getScaledY();

        final int mark = Draw.mark(draw);
        final float versionWidth = Text.width(TENACITY_SMALL_FONT, versionText, versionSize);
        if (Effects.bloom(draw)) {
            final long glow = Effects.beginBloom(draw);
            Text.gradient(draw, TENACITY_FONT, name, x + paddingX, y + height - 6F, nameSize, colors.first, colors.second, false);
            Text.gradient(draw, TENACITY_SMALL_FONT, versionText, x + width - versionWidth - 6F, y + paddingTop + 3F, versionSize,
                    ColorUtility.applyOpacity(ColorUtility.darker(colors.first, 0.25F), 0.75F),
                    ColorUtility.applyOpacity(ColorUtility.darker(colors.second, 0.25F), 0.75F), false);
            Effects.endBloomOnly(draw, glow);
        }
        final int shadowStart = ColorUtility.applyOpacity(ColorUtility.darker(colors.first, 0.45F), 0.9F);
        final int shadowEnd = ColorUtility.applyOpacity(ColorUtility.darker(colors.second, 0.45F), 0.9F);
        Text.gradient(draw, TENACITY_FONT, name, x + paddingX + 0.8F, y + height - 5.2F, nameSize, shadowStart, shadowEnd, false);
        Text.gradient(draw, TENACITY_FONT, name, x + paddingX, y + height - 6F, nameSize, colors.first, colors.second, false);
        final int versionStart = ColorUtility.applyOpacity(ColorUtility.darker(colors.first, 0.35F), 0.82F);
        final int versionEnd = ColorUtility.applyOpacity(ColorUtility.darker(colors.second, 0.35F), 0.82F);
        final int versionShadowStart = ColorUtility.applyOpacity(ColorUtility.darker(colors.first, 0.55F), 0.8F);
        final int versionShadowEnd = ColorUtility.applyOpacity(ColorUtility.darker(colors.second, 0.55F), 0.8F);
        Text.gradient(draw, TENACITY_SMALL_FONT, versionText, x + width - versionWidth - 5.2F, y + paddingTop + 3.8F, versionSize,
                versionShadowStart, versionShadowEnd, false);
        Text.gradient(draw, TENACITY_SMALL_FONT, versionText, x + width - versionWidth - 6F, y + paddingTop + 3F, versionSize,
                versionStart, versionEnd, false);
        Draw.zoom(draw, mark, x + width / 2F, y + height / 2F, scale);
    }

    private String formatChannelName(final ReleaseInfo.ReleaseChannel channel) {
        final String raw = channel.toString();
        return raw.isEmpty() ? raw : Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    private void renderNewWatermark(final ImDrawList draw, final Pair<Integer, Integer> colors, final WatermarkSettings.WatermarkMode mode) {
        final float scale = this.settings.getScale();
        final long time = System.currentTimeMillis();

        final boolean glitching = time % 3000L < 120L;
        final float glitchX1 = glitching ? (float) (Math.random() * 4 - 2) : 0;
        final float glitchX2 = glitching ? (float) (Math.random() * 4 - 2) : 0;

        float offsetX = 0;
        if (mc.player != null) {
            final float currentYaw = mc.player.getYaw();
            if (firstRender) {
                lastYaw = currentYaw;
                firstRender = false;
            }
            offsetX = Math.max(-2.5f, Math.min(2.5f, currentYaw - lastYaw));
            lastYaw = currentYaw;
        }

        final String name = ReleaseInfo.NAME;
        final String channel = ReleaseInfo.CHANNEL.toString();

        final float nameWidth = Text.width(FONT, name, FONT_SIZE);
        final float channelWidth = Text.width(FONT, channel, FONT_SIZE);
        final float maxTextWidth = Math.max(nameWidth, channelWidth);

        final float progress = (time % 10000L) / 10000F;
        final float wipeProgress;
        if (progress < 0.45f) {
            wipeProgress = 0;
        } else if (progress < 0.50f) {
            wipeProgress = (progress - 0.45f) / 0.05f;
        } else if (progress < 0.95f) {
            wipeProgress = 1;
        } else {
            wipeProgress = 1.0f - (progress - 0.95f) / 0.05f;
        }

        final float paddingH = 10;
        final float paddingV = 5;
        final float rectWidth = maxTextWidth + paddingH * 2;
        final float rectHeight = FONT_SIZE + paddingV * 2;
        final var screenPosition = this.settings.getScreenPosition();
        screenPosition.setWidth(rectWidth * scale);
        screenPosition.setHeight(rectHeight * scale);
        final float x = screenPosition.getScaledX();
        final float y = screenPosition.getScaledY();

        final Layout layout = new Layout(x + rectWidth / 2F, y + rectHeight / 2F, scale);
        final int mark = Draw.mark(draw);

        if (glitching) {
            layout.clip(draw, x - 10, y, rectWidth + 20, rectHeight / 2F);
            renderPill(draw, layout, colors, mode, x + glitchX1, y, rectWidth, rectHeight, paddingV, name, nameWidth, channel, channelWidth, wipeProgress, offsetX, time);
            Draw.unclip(draw);
            layout.clip(draw, x - 10, y + rectHeight / 2F, rectWidth + 20, rectHeight / 2F);
            renderPill(draw, layout, colors, mode, x + glitchX2, y, rectWidth, rectHeight, paddingV, name, nameWidth, channel, channelWidth, wipeProgress, offsetX, time);
            Draw.unclip(draw);
        } else {
            renderPill(draw, layout, colors, mode, x, y, rectWidth, rectHeight, paddingV, name, nameWidth, channel, channelWidth, wipeProgress, offsetX, time);
        }

        Draw.zoom(draw, mark, layout.pivotX, layout.pivotY, scale);
    }

    private void renderPill(final ImDrawList draw, final Layout layout, final Pair<Integer, Integer> colors, final WatermarkSettings.WatermarkMode mode,
                            final float x, final float y, final float rectWidth, final float rectHeight, final float paddingV,
                            final String name, final float nameWidth, final String channel, final float channelWidth,
                            final float wipeProgress, final float offsetX, final long time) {
        final float radius = rectHeight / 2f;
        if (this.settings.isBlur()) {
            Effects.blur(draw, x, y, x + rectWidth, y + rectHeight, radius, 0, overlay.getBlurSampleOpacity());
        }
        if (this.settings.isGlow()) {
            final float t = (float) ((time % 4000L) / 4000.0);
            final float angle = t * 360F;
            final int a1 = (int) (90 + 50 * Math.sin(t * Math.PI * 2));
            final int a2 = (int) (70 + 60 * Math.sin((t + 0.25F) * Math.PI * 2));
            final int c1 = ColorUtility.applyOpacity(colors.first, Math.max(0, Math.min(255, a1)));
            final int c2 = ColorUtility.applyOpacity(colors.second, Math.max(0, Math.min(255, a2)));
            Draw.gradient(draw, x, y, rectWidth, rectHeight, radius, c1, c2, angle);
            Draw.gradient(draw, x, y, rectWidth, rectHeight, radius, c2, c1, angle + 110F);
        }
        overlay.tint(draw, x, y, rectWidth, rectHeight, radius);

        final boolean bloom = Effects.bloom(draw);
        if (bloom && mode != WatermarkSettings.WatermarkMode.NEW2) {
            final long glow = Effects.beginBloom(draw);
            Draw.outline(draw, x, y, rectWidth, rectHeight, radius, 1.0f, colors.first);
            Effects.endBloomOnly(draw, glow);
        }

        final long glow = Effects.beginBloom(draw);
        if (mode == WatermarkSettings.WatermarkMode.NEW2) {
            final float animationProgress = (time % 3000L) / 3000F;
            final float startProgress = animationProgress < 0.5f ? 0 : (animationProgress - 0.5f) / 0.5f;
            final float endProgress = animationProgress < 0.5f ? animationProgress / 0.5f : 1.0f;
            for (int s = 1; s <= 3; s++) {
                final float stepRatio = s / 3F;
                final int ghostColor = ColorUtility.applyOpacity(colors.first, (int) (160 * (1.0f - stepRatio * 0.7f)));
                Draw.capsuleProgress(draw, x + offsetX * stepRatio, y, rectWidth, rectHeight, radius, 1.0f, startProgress, endProgress, ghostColor);
            }
            Draw.capsuleProgress(draw, x, y, rectWidth, rectHeight, radius, 1.0f, startProgress, endProgress, colors.first);
        }

        final float wipeX = x + rectWidth * (1.0f - wipeProgress);
        final float baseline = y + paddingV + FONT_SIZE - 1;

        layout.clip(draw, x, y, wipeX - x, rectHeight);
        Text.ghost(draw, FONT, name, x + rectWidth / 2f - nameWidth / 2f, baseline, FONT_SIZE, colors.first, colors.second, offsetX, 0);
        Draw.unclip(draw);

        layout.clip(draw, wipeX, y, x + rectWidth - wipeX, rectHeight);
        Text.ghost(draw, FONT, channel, x + rectWidth / 2f - channelWidth / 2f, baseline, FONT_SIZE, colors.first, colors.second, offsetX, 0);
        Draw.unclip(draw);

        if (wipeProgress > 0 && wipeProgress < 1) {
            final float linePadding = 3.5f;
            Draw.rect(draw, wipeX - 0.5f, y + linePadding, 1, rectHeight - linePadding * 2, colors.first);
        }
        if (bloom) {
            Effects.endBloom(draw, glow);
        }
    }

    private record Layout(float pivotX, float pivotY, float scale) {
        float x(final float value) {
            return pivotX + (value - pivotX) * scale;
        }

        float y(final float value) {
            return pivotY + (value - pivotY) * scale;
        }

        void clip(final ImDrawList draw, final float left, final float top, final float width, final float height) {
            draw.pushClipRect(x(left), y(top), x(left + width), y(top + height), true);
        }
    }

    @Override
    public boolean isActive() {
        return !mc.getDebugHud().shouldShowDebugHud() && this.settings.isEnabled();
    }

    @Override
    public boolean isBloom() {
        return this.settings.isBloom();
    }
}
