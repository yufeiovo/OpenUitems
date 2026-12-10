package wtf.uitems.client.screen.click.dropdown.panel.property.impl;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.feature.module.property.impl.mode.ModeProperty;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyPanel;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.ClientTheme;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

public final class ModePropertyComponent extends PropertyPanel<ModeProperty<?>> {

    private static final float JELLO_CONTROL_WIDTH = 123F;
    private static final float JELLO_ROW_HEIGHT = 27F;

    private final Animation expandAnimation = new Animation(Easing.DECELERATE, 125);
    private boolean expanded;

    public ModePropertyComponent(ModeProperty<?> property) {
        super(property);
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(draw, context, mouseX, mouseY, delta);

        expandAnimation.run(expanded ? 1 : 0);

        final Font font = Font.PRODUCT_SANS_MEDIUM;
        final Font fontBold = Font.PRODUCT_SANS_BOLD;

        if (PropertyPanel.isJelloStyle()) {
            final int visibleModes = getVisibleModeCount();
            final float expandedHeight = visibleModes * JELLO_ROW_HEIGHT * expandAnimation.getValue();
            setHeight(JELLO_ROW_HEIGHT + expandedHeight);

            final Font labelFont = Font.PRODUCT_SANS_REGULAR;
            final float controlX = x + width - JELLO_CONTROL_WIDTH;
            final float controlY = y;
            final float totalHeight = JELLO_ROW_HEIGHT + expandedHeight;

            Text.draw(draw, labelFont, getProperty().getName(), x, y + 14F, 9F, 0xFF3F3F3F);

            if (expandAnimation.getValue() > 0.001F) {
                Draw.softShadow(draw, controlX, controlY, JELLO_CONTROL_WIDTH, totalHeight, 6F, 14F, 0F, ColorUtility.applyOpacity(0x000000, 0.08F * expandAnimation.getValue()));
                Draw.rounded(draw, controlX, controlY, JELLO_CONTROL_WIDTH, totalHeight, 6F, ColorUtility.applyOpacity(0xFFFFFF, 0.5F));
                Draw.outline(draw, controlX, controlY, JELLO_CONTROL_WIDTH, totalHeight, 6F, 0.6F, ColorUtility.applyOpacity(0x000000, 0.06F));
            }

            final String valueText = getProperty().getValue().toString();
            Text.draw(draw, labelFont, valueText, controlX + 10F, y + 14F, 8F, 0xFF8F8F8F);
            if (getProperty().isTheme()) {
                final Pair<Integer, Integer> colors = ClientTheme.valueOf(getProperty().getValue().name()).getColors();
                final float valueWidth = Text.width(labelFont, valueText, 8F);
                final float colorX = Math.min(controlX + 10F + valueWidth + 8F, controlX + JELLO_CONTROL_WIDTH - 34F);
                Draw.rounded(draw, colorX, y + 8.7F, 7F, 7F, 2.5F, colors.first);
                Draw.rounded(draw, colorX + 9F, y + 8.7F, 7F, 7F, 2.5F, colors.second);
            }
            Text.draw(draw, labelFont, ">", controlX + JELLO_CONTROL_WIDTH - 12F, y + 11.9F, 10F, 0xFFC3C3C3, Text.CENTER | Text.MIDDLE);

            if (visibleModes > 0) {
                Draw.clip(draw, controlX, controlY, JELLO_CONTROL_WIDTH, totalHeight);
                final float alpha = expandAnimation.getValue();
                float optionY = y + JELLO_ROW_HEIGHT;
                for (final Enum<?> mode : getProperty().getValues()) {
                    if (mode == null || mode == getProperty().getValue()) {
                        continue;
                    }

                    if (HoverUtility.isHovering(controlX, optionY, JELLO_CONTROL_WIDTH, JELLO_ROW_HEIGHT, mouseX, mouseY)) {
                        Draw.rounded(draw, controlX + 3F, optionY + 2F, JELLO_CONTROL_WIDTH - 6F, JELLO_ROW_HEIGHT - 4F, 4F, ColorUtility.applyOpacity(0x000000, 0.035F * alpha));
                    }

                    Text.draw(draw, labelFont, mode.toString(), controlX + 10F, optionY + 14F, 8F, ColorUtility.applyOpacity(0xFF9A9A9A, alpha));
                    if (getProperty().isTheme()) {
                        final Pair<Integer, Integer> colors = ClientTheme.valueOf(mode.name()).getColors();
                        final float valueWidth = Text.width(labelFont, mode.toString(), 8F);
                        final float colorX = Math.min(controlX + 10F + valueWidth + 8F, controlX + JELLO_CONTROL_WIDTH - 34F);
                        Draw.rounded(draw, colorX, optionY + 8.7F, 7F, 7F, 2.5F, ColorUtility.applyOpacity(colors.first, alpha));
                        Draw.rounded(draw, colorX + 9F, optionY + 8.7F, 7F, 7F, 2.5F, ColorUtility.applyOpacity(colors.second, alpha));
                    }
                    optionY += JELLO_ROW_HEIGHT;
                }
                Draw.unclip(draw);
            }
            return;
        }

        Text.draw(draw, font, getProperty().getName(), x + 5, y + 9.5F, 7, getTitleColor());

        final float padding = 2;

        final float rectX = x + 3;
        final float rectY = y + padding + 11.5F;
        final float rectWidth = width - 5 - padding;
        final float rectHeight = height - padding - (32 - DEFAULT_HEIGHT);
        if (!PropertyPanel.modernStyle) {
            Draw.rounded(draw, rectX, rectY, rectWidth, rectHeight, 4, ColorUtility.applyOpacity(0xff000000, 0.25F));
        }
        Text.draw(draw, fontBold, getProperty().getValue().toString(), rectX + 4, rectY + 10, 7, -1);

        if (getProperty().isTheme()) {
            final Pair<Integer, Integer> colors = ClientTheme.valueOf(getProperty().getValue().name()).getColors();
            final float valueWidth = Text.width(fontBold, getProperty().getValue().toString(), 7);

            Draw.rounded(draw, rectX + valueWidth + 7, rectY + 4F, 7, 7, 2, colors.first);
            Draw.rounded(draw, rectX + valueWidth + 16, rectY + 4F, 7, 7, 2, colors.second);
        }

        final String expandIcon = "\ue5cf";
        final float iconSize = 9;
        final float iconWidth = Text.width(Font.MATERIAL_ICONS, expandIcon, iconSize);
        final float iconX = rectX + rectWidth - 12 + iconWidth / 2F;
        final float iconY = rectY + 2.5F + iconSize / 2F;
        final int mark = Draw.mark(draw);
        Text.draw(draw, Font.MATERIAL_ICONS, expandIcon, iconX, iconY, iconSize, -1, Text.CENTER | Text.MIDDLE);
        Draw.turn(draw, mark, iconX, iconY, expandAnimation.getValue() * 180);

        int addedHeight = 0;
        if (expandAnimation.getValue() > 0) {
            Draw.clip(draw, rectX, rectY, rectWidth, rectHeight);
            for (final Enum<?> mode : getProperty().getValues()) {
                if (mode == null || mode == getProperty().getValue()) continue;

                Text.draw(draw, font, mode.toString(), rectX + 4, rectY + 9.5F + 13 + addedHeight, 7, -1);

                if (getProperty().isTheme()) {
                    final Pair<Integer, Integer> colors = ClientTheme.valueOf(mode.name()).getColors();
                    Draw.rounded(draw, rectX + width - 5 - padding - 20.5F, rectY + 3.5F + 13 + addedHeight, 7, 7, 2.5F, colors.first);
                    Draw.rounded(draw, rectX + width - 5 - padding - 12, rectY + 3.5F + 13 + addedHeight, 7, 7, 2.5F, colors.second);
                }

                addedHeight += 13;
            }
            Draw.unclip(draw);
        }

        setHeight(32 + addedHeight * expandAnimation.getValue());
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (PropertyPanel.isJelloStyle()) {
            final float controlX = x + width - JELLO_CONTROL_WIDTH;

            if (HoverUtility.isHovering(controlX, y, JELLO_CONTROL_WIDTH, JELLO_ROW_HEIGHT, mouseX, mouseY) && button == 1) {
                expanded = !expanded;
                return;
            }

            if (expanded) {
                float optionY = y + JELLO_ROW_HEIGHT;
                for (final Enum<?> mode : getProperty().getValues()) {
                    if (mode == null || mode == getProperty().getValue()) {
                        continue;
                    }

                    if (HoverUtility.isHovering(controlX, optionY, JELLO_CONTROL_WIDTH, JELLO_ROW_HEIGHT, mouseX, mouseY) && button == 0) {
                        getProperty().setValueOrdinal(mode.ordinal());
                        expanded = false;
                        return;
                    }
                    optionY += JELLO_ROW_HEIGHT;
                }
            }
            return;
        }

        if (HoverUtility.isHovering(x, y, width, 32, mouseX, mouseY) && button == 1) {
            expanded = !expanded;
            return;
        }

        if (expanded) {
            final float padding = 2;

            final float rectX = x + 3;
            final float rectY = y + padding + 11.5F;
            final float rectWidth = width - 8 - padding - (6 / 2F);

            int addedHeight = 0;
            for (final Enum<?> mode : getProperty().getValues()) {
                if (mode == null || mode.ordinal() == getProperty().getValue().ordinal()) continue;

                if (HoverUtility.isHovering(rectX, rectY + 13 + addedHeight, rectWidth, 13, mouseX, mouseY)) {
                    getProperty().setValueOrdinal(mode.ordinal());
                    expanded = false;
                }

                addedHeight += 13;
            }
        }
    }

    private int getVisibleModeCount() {
        int count = 0;
        for (final Enum<?> mode : getProperty().getValues()) {
            if (mode != null && mode != getProperty().getValue()) {
                count++;
            }
        }
        return count;
    }
}
