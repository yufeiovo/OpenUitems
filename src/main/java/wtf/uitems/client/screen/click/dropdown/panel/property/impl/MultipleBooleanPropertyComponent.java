package wtf.uitems.client.screen.click.dropdown.panel.property.impl;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Colors;
import wtf.uitems.client.feature.module.property.impl.bool.BooleanProperty;
import wtf.uitems.client.feature.module.property.impl.bool.MultipleBooleanProperty;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyPanel;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.ColorUtility;

public final class MultipleBooleanPropertyComponent extends PropertyPanel<MultipleBooleanProperty> {

    private static final Font FONT = Font.PRODUCT_SANS_MEDIUM;

    public MultipleBooleanPropertyComponent(final MultipleBooleanProperty property) {
        super(property);
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(draw, context, mouseX, mouseY, delta);

        final MultipleBooleanProperty property = getProperty();

        Text.draw(draw, FONT, property.getName(), x + 5, y + 8.5F, 7, getTitleColor());

        float addedHeight = processText(null, x, y, width);

        final float boxX = x + 5;
        final float boxY = y + 13;
        final float boxWidth = width - 10;
        final float boxHeight = 10 + addedHeight;
        final float radius = 2.5F;

        if (PropertyPanel.isJelloStyle() && !PropertyPanel.modernStyle) {
            Draw.outline(draw, boxX, boxY, boxWidth, boxHeight, radius, 1F, getFieldOutlineColor());
            Draw.rounded(draw, boxX, boxY, boxWidth, boxHeight, radius, getFieldBackgroundColor());
        } else if (!PropertyPanel.modernStyle) {
            Draw.outline(draw, boxX, boxY, boxWidth, boxHeight, radius, 1.5F, 0xff505050);
            Draw.rounded(draw, boxX, boxY, boxWidth, boxHeight, radius, 0xff191919);
        }

        setHeight(DEFAULT_HEIGHT + boxHeight);

        processText(draw, x, y, width);
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        final Font font = FONT;

        float addedHeight = 0;
        float currentLineLength = 2;

        for (final BooleanProperty booleanProperty : getProperty().getValue()) {
            if (booleanProperty.isHidden()) {
                continue;
            }

            final float elementWidth = Text.width(font, booleanProperty.getName(), 6) + 8.75F;

            if (currentLineLength + elementWidth > width - 10) {
                addedHeight += 10;
                currentLineLength = 2;
            }

            if (HoverUtility.isHovering(x + 4.5F + currentLineLength, y + 13 + addedHeight + 7 - 5.5F, elementWidth - 4, 8.5F, mouseX, mouseY)) {
                booleanProperty.toggle();
            }

            currentLineLength += elementWidth - 2.5F;
        }
    }

    private float processText(final ImDrawList draw, final float x, final float y, final float width) {
        final Font font = FONT;

        float addedHeight = 0;
        float currentLineLength = 2;

        for (final BooleanProperty booleanProperty : getProperty().getValue()) {
            if (booleanProperty.isHidden()) {
                continue;
            }

            final float elementWidth = Text.width(font, booleanProperty.getName(), 6) + 8.75F;

            if (currentLineLength + elementWidth > width - 10) {
                addedHeight += 10;
                currentLineLength = 2;
            }

            if (draw != null) {
                final float pillX = x + 4.5F + currentLineLength;
                final float pillY = y + 13 + addedHeight + 7 - 5.5F;
                final float pillW = elementWidth - 4;
                final float pillH = 8.5F;
                final float textX = x + 7 + currentLineLength;
                final float textY = y + 13 + addedHeight + 8F;
                if (PropertyPanel.modernStyle) {
                    Effects.blur(draw, pillX, pillY, pillX + pillW, pillY + pillH, 2.5F);
                    if (booleanProperty.getValue()) {
                        final com.ibm.icu.impl.Pair<Integer, Integer> themeColors = ColorUtility.getClientTheme();
                        Draw.gradient(draw, pillX, pillY, pillW, pillH, 2.5F, ColorUtility.applyOpacity(themeColors.first, 0.45F), ColorUtility.applyOpacity(themeColors.second, 0.45F), 0);
                        Text.draw(draw, font, booleanProperty.getName(), textX, textY, 6, 0xFFFFFFFF);
                    } else {
                        Draw.rounded(draw, pillX, pillY, pillW, pillH, 2.5F, ColorUtility.applyOpacity(0xFFFFFFFF, 0.36F));
                        Text.draw(draw, font, booleanProperty.getName(), textX, textY, 6, 0xFF000000);
                    }
                } else if (PropertyPanel.isJelloStyle()) {
                    Draw.rounded(draw, pillX, pillY, pillW, pillH, 2.5F, booleanProperty.getValue() ? ColorUtility.applyOpacity(getAccentColor(), 0.22F) : 0x0A000000);
                    Draw.outline(draw, pillX, pillY, pillW, pillH, 2.5F, 0.8F, booleanProperty.getValue() ? ColorUtility.applyOpacity(getAccentColor(), 0.28F) : 0x10000000);
                    Text.draw(draw, font, booleanProperty.getName(), textX, textY, 6, booleanProperty.getValue() ? 0xFF2E86FF : 0xFF6F6F6F);
                } else {
                    Draw.rounded(draw, pillX, pillY, pillW, pillH, 2.5F, booleanProperty.getValue() ? ColorUtility.applyOpacity(ColorUtility.getClientTheme().first, 0.4F) : ColorUtility.darker(ColorUtility.MUTED_COLOR, 0.6F));
                    Text.draw(draw, font, booleanProperty.getName(), textX, textY, 6, booleanProperty.getValue() ? ColorUtility.applyOpacity(-1, 0.9F) : Colors.LIGHT_GRAY);
                }
            }

            currentLineLength += elementWidth - 2.5F;
        }

        return addedHeight + 1.5F;
    }

}
