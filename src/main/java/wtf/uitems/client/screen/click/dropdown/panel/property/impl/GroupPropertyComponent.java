package wtf.uitems.client.screen.click.dropdown.panel.property.impl;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.utility.KeyInput;
import wtf.uitems.client.feature.module.property.impl.GroupProperty;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyPanel;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyProvider;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

public final class GroupPropertyComponent extends PropertyPanel<GroupProperty> {

    private final PropertyProvider propertyProvider;

    private final Animation expandAnimation = new Animation(Easing.DECELERATE, 125);
    private boolean expanded;

    public GroupPropertyComponent(final GroupProperty property) {
        super(property);

        this.propertyProvider = new PropertyProvider(property, this::isExpandedAnimation, null);
    }

    private boolean isExpandedAnimation() {
        return expanded || expandAnimation.getValue() > 0F;
    }

    @Override
    public void close() {
        propertyProvider.close();
    }

    @Override
    public void init() {
        propertyProvider.init();
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(draw, context, mouseX, mouseY, delta);

        expandAnimation.run(expanded ? 1 : 0);

        final float padding = 3;
        final float animatedPadding = padding * (1 - expandAnimation.getValue());

        final float rectWidth = this.width;

        final float adjustedX = x + animatedPadding;
        final float adjustedY = y + animatedPadding;
        final float adjustedWidth = rectWidth - (animatedPadding * 2);
        final float adjustedHeight = 22 - (animatedPadding * 2);

        final float cornerRadius = 4 * (1 - expandAnimation.getValue());
        final Font font = Font.PRODUCT_SANS_BOLD;

        Text.draw(draw, font,
                getProperty().getName(),
                adjustedX + (adjustedWidth - Text.width(font, getProperty().getName(), 7)) / 2,
                y + 13.5F, 7, getTitleColor()
        );

        final String expandIcon = "\ue5cf";
        final float iconSize = 12;
        final float iconWidth = Text.width(Font.MATERIAL_ICONS, expandIcon, iconSize);
        final float iconX = x + padding + rectWidth - 20 + iconWidth / 2F;
        final float iconY = y + 5 + iconSize / 2F;
        final int mark = Draw.mark(draw);
        Text.draw(draw, Font.MATERIAL_ICONS, expandIcon, iconX, iconY, iconSize, -1, Text.CENTER | Text.MIDDLE);
        Draw.turn(draw, mark, iconX, iconY, expandAnimation.getValue() * 180);

        Draw.clip(draw, x, y, width, height);
        propertyProvider.setX(x);
        propertyProvider.setY(y + 22);
        propertyProvider.setWidth(width);
        propertyProvider.render(draw, context, mouseX, mouseY, delta);
        Draw.unclip(draw);

        final float height = propertyProvider.getExtraHeight();
        setHeight((height * expandAnimation.getValue()) + 22);
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (HoverUtility.isHovering(x, y, width, 17, mouseX, mouseY)) {
            expanded = !expanded;
        }

        propertyProvider.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void keyPressed(KeyInput keyInput) {
        propertyProvider.keyPressed(keyInput);
    }

    @Override
    public void charTyped(char chr, int modifiers) {
        propertyProvider.charTyped(chr, modifiers);
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        propertyProvider.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        propertyProvider.mouseReleased(mouseX, mouseY, button);
    }
}
