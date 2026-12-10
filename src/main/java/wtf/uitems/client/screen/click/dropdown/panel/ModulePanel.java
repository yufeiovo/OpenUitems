package wtf.uitems.client.screen.click.dropdown.panel;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.utility.KeyInput;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.binding.repository.BindRepository;
import wtf.uitems.client.binding.type.InputType;
import wtf.uitems.client.feature.module.Module;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.dropdown.component.OpalPanelComponent;
import wtf.uitems.client.screen.click.dropdown.DropdownClickGUI;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyProvider;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.Optional;

public final class ModulePanel extends OpalPanelComponent {

    private final Module module;

    private Animation hoverAnimation, toggleAnimation;
    private final Animation expandAnimation = new Animation(Easing.DECELERATE, 125);

    private boolean lastModule, expanded, selectingBind;

    private final PropertyProvider propertyProvider;

    private final BindRepository bindRepository = OpalClient.getInstance().getBindRepository();

    public ModulePanel(final Module module) {
        this.module = module;

        this.propertyProvider = new PropertyProvider(module, this::isExpandedAnimation, this::isLastModule);
    }

    private boolean isExpandedAnimation() {
        return expanded || expandAnimation.getValue() > 0F;
    }

    public boolean isExpanded() {
        return expanded;
    }

    @Override
    public void render(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        handleAnimations(mouseX, mouseY);

        final int baseColor = 0xff1e1e2d;

        final Font font = module.isEnabled() ? Font.PRODUCT_SANS_BOLD : Font.PRODUCT_SANS_MEDIUM;

        final Pair<Integer, Integer> colors = ColorUtility.getClientTheme();
        final int from = ColorUtility.applyOpacity(colors.first, toggleAnimation.getValue());
        final int to = ColorUtility.applyOpacity(colors.second, toggleAnimation.getValue());
        if (!lastModule) {
            Effects.blur(draw, x, y, x + width, y + height, 0);
            Draw.rect(draw, x, y, width, height, ColorUtility.applyOpacity(baseColor, 0.7F));
            Draw.gradient(draw, x, y, width, height, 0, from, to, 0);
        } else {
            Effects.blur(draw, x, y, x + width, y + height, 5, BOTTOM, 1);
            Draw.rounded(draw, x, y, width, height, 0, 0, 5, 5, ColorUtility.applyOpacity(baseColor, 0.7F));
            Draw.gradient(draw, x, y, width, height, 0, 0, 5, 5, from, to, 0);
        }

        Draw.clip(draw, x, y, width, height);
        {
            final int color = module.isEnabled() ? -1 : ColorUtility.darker(-1, 0.2F);

            Text.draw(draw, font, module.getName(), x + 6, y + 12.5F, 8, color);

            if (propertyProvider.isHasProperties() && !selectingBind && !DropdownClickGUI.displayingBinds) {
                final String expandIcon = "\ue5cf";
                final float iconSize = 12;
                final float iconWidth = Text.width(Font.MATERIAL_ICONS, expandIcon, iconSize);
                final float iconX = x + width - 17 + iconWidth / 2F;
                final float iconY = y + 4 + iconSize / 2F;
                final int mark = Draw.mark(draw);
                Text.draw(draw, Font.MATERIAL_ICONS, expandIcon, iconX, iconY, iconSize, color, Text.CENTER | Text.MIDDLE);
                Draw.turn(draw, mark, iconX, iconY, expandAnimation.getValue() * 180);
            }

            final Optional<Pair<Integer, InputType>> bind = bindRepository.getBindingService().getKeyFromBindable(module);

            String keyString = null;
            if (selectingBind) {
                keyString = Formatting.GRAY + "[" + Formatting.WHITE + "..." + Formatting.GRAY + "]";
            } else if (DropdownClickGUI.displayingBinds && bind.isPresent()) {
                final String key = bindRepository.getNameFromInteger(bind.get().first);
                keyString = Formatting.GRAY + "[" + Formatting.WHITE + key + Formatting.GRAY + "]";
            }

            if (keyString != null) {
                Text.draw(draw, Font.PRODUCT_SANS_MEDIUM, keyString, x + width - Text.width(font, keyString, 7) - 5, y + 12, 7, -1);
            }

            if (!expandAnimation.isFinished() || isExpanded()) {
                propertyProvider.setX(x);
                propertyProvider.setY(y + 20);
                propertyProvider.setWidth(width);
                propertyProvider.render(draw, context, mouseX, mouseY, delta);
            }
        }
        Draw.unclip(draw);
    }

    private static final int BOTTOM = Draw.roundingFlags(false, false, true, true);

    private void handleAnimations(final float mouseX, final float mouseY) {
        final float hoverFactor = HoverUtility.isHovering(x, y, width, height - (isExpanded() ? propertyProvider.getExtraHeight() : 0), mouseX, mouseY) ? 0.7F : 0;
        if (this.hoverAnimation == null) {
            this.hoverAnimation = new Animation(Easing.DECELERATE, 150);
            this.hoverAnimation.setValue(hoverFactor);
        } else {
            this.hoverAnimation.run(hoverFactor);
        }

        final float toggledFactor = module.isEnabled() ? 0.4F : 0;
        if (this.toggleAnimation == null) {
            this.toggleAnimation = new Animation(Easing.DECELERATE, 150);
            this.toggleAnimation.setValue(toggledFactor);
        } else {
            this.toggleAnimation.run(toggledFactor);
        }
    }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (selectingBind) {
            bindRepository.getBindingService().clearBindings(module);
            bindRepository.getBindingService().register(button, module, InputType.MOUSE);
            selectingBind = DropdownClickGUI.selectingBind = false;
            return;
        }

        if (HoverUtility.isHovering(x, y, width, height - (isExpanded() ? propertyProvider.getExtraHeight() : 0), mouseX, mouseY)) {
            switch (button) {
                case 0 -> module.toggle();
                case 1 -> {
                    if (!module.getPropertyList().isEmpty()) {
                        expanded = !expanded;
                    }
                }
                case 2 -> {
                    selectingBind = DropdownClickGUI.selectingBind = true;
                }
            }
        }

        propertyProvider.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void keyPressed(KeyInput keyInput) {
        if (selectingBind) {
            bindRepository.getBindingService().clearBindings(module);
            if (keyInput.key() != GLFW.GLFW_KEY_ESCAPE) {
                bindRepository.getBindingService().register(keyInput.key(), module, InputType.KEYBOARD);
            }
            selectingBind = DropdownClickGUI.selectingBind = false;
            return;
        }

        propertyProvider.keyPressed(keyInput);
    }

    @Override
    public void charTyped(char chr, int modifiers) {
        propertyProvider.charTyped(chr, modifiers);
    }

    public float getAddedHeight() {
        return this.propertyProvider.getExtraHeight();
    }

    public Animation getExpandAnimation() {
        return expandAnimation;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        propertyProvider.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void mouseReleased(double mouseX, double mouseY, int button) {
        propertyProvider.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void init() {
        propertyProvider.init();
    }

    @Override
    public void close() {
        propertyProvider.close();
    }

    public void setLastModule(final boolean lastModule) {
        this.lastModule = lastModule;
    }

    public boolean isLastModule() {
        return lastModule;
    }

    public Module getModule() {
        return module;
    }

}
