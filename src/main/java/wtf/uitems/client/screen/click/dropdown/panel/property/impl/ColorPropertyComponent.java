package wtf.uitems.client.screen.click.dropdown.panel.property.impl;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.feature.module.property.impl.ColorProperty;
import wtf.uitems.client.renderer.imgui.Colors;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyPanel;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.awt.*;

public final class ColorPropertyComponent extends PropertyPanel<ColorProperty> {

    private boolean expanded;

    private ColorDragType colorDragType;

    private final Animation expandAnimation = new Animation(Easing.DECELERATE, 125);

    public ColorPropertyComponent(final ColorProperty property) {
        super(property);
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(draw, context, mouseX, mouseY, delta);

        expandAnimation.run(expanded ? 1 : 0);

        Text.draw(draw, Font.PRODUCT_SANS_MEDIUM, getProperty().getName(), x + 5, y + 10.5F, 7, getTitleColor());
        Draw.rounded(draw, x + width - 22, y + 3.5F, 18, 10, 3, getProperty().getValue());

        final float xPos = x + 5;
        final float yPos = y + DEFAULT_HEIGHT;
        final float w = 65;
        final float h = 50;

        if (expandAnimation.getValue() > 0 && mouseX != -1) {
            switch (colorDragType) {
                case HUE -> getProperty().setHue(Math.min(1, Math.max(0, ((mouseY - yPos) / h))));
                case PICKER -> {
                    getProperty().setSaturation(Math.min(1, Math.max(0, (mouseX - xPos) / w)));
                    getProperty().setBrightness(Math.min(1, Math.max(0, 1 - ((mouseY - yPos) / h))));
                }
                case null, default -> {
                }
            }

            final float[] hsb = getProperty().getHSB();
            getProperty().updateValue();

            Draw.clip(draw, x, y, width, height);
            final int hue = Color.getHSBColor(hsb[0], 1, 1).getRGB();
            final int white = Colors.im(0xFFFFFFFF);
            final int clear = Colors.im(0x00FFFFFF);
            final int black = Colors.im(0xFF000000);
            final int none = Colors.im(0x00000000);
            Draw.rect(draw, xPos, yPos, w, h, hue);
            draw.addRectFilledMultiColor(xPos, yPos, xPos + w, yPos + h, white, clear, clear, white);
            draw.addRectFilledMultiColor(xPos, yPos, xPos + w, yPos + h, none, none, black, black);
            Draw.hue(draw, xPos + w + 5, yPos, 8, h);
            Draw.unclip(draw);
        }

        setHeight(DEFAULT_HEIGHT + (h * expandAnimation.getValue()));
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (HoverUtility.isHovering(x, y, width, DEFAULT_HEIGHT, mouseX, mouseY) && button == 1) {
            expanded = !expanded;
            return;
        }

        if (button == 0) {
            final float xPos = x + 5;
            final float yPos = y + DEFAULT_HEIGHT;
            final float w = 65;
            final float h = 50;

            if (HoverUtility.isHovering(xPos, yPos, w, h, mouseX, mouseY)) {
                colorDragType = ColorDragType.PICKER;
            } else if (HoverUtility.isHovering(xPos + w + 5, yPos, 8, h, mouseX, mouseY)) {
                colorDragType = ColorDragType.HUE;
            }
        }
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        colorDragType = ColorDragType.NONE;
    }

    private enum ColorDragType {
        PICKER,
        HUE,
        OPACITY,
        NONE
    }
}
