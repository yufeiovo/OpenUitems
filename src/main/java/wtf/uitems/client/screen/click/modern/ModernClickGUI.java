package wtf.uitems.client.screen.click.modern;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.module.Module;
import wtf.uitems.client.feature.module.ModuleCategory;
import wtf.uitems.client.feature.module.impl.visual.ClickGUIModule;
import wtf.uitems.client.feature.module.property.Property;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.screen.click.AbstractClickGui;
import wtf.uitems.client.screen.click.dropdown.panel.property.PropertyPanel;
import wtf.uitems.utility.misc.HoverUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.Scroller;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.*;

import static wtf.uitems.client.Constants.mc;

public final class ModernClickGUI extends AbstractClickGui {
    private static final int LEFT_MIDDLE = Text.LEFT | Text.MIDDLE;
    private static final int SIDEBAR_CORNERS = Draw.roundingFlags(true, false, false, true);
    private static final String EXPAND = "";
    private static final String COLLAPSE = "";

    private ModuleCategory selectedCategory = ModuleCategory.COMBAT;
    private final Animation openAnimation = new Animation(Easing.EASE_OUT_QUINT, 250);
    private boolean closing;

    private float x, y, width, height;
    private final Scroller scroller = new Scroller();

    private final Map<Module, Boolean> expandedModules = new HashMap<>();
    private final Map<Module, List<PropertyPanel<?>>> propertyPanels = new HashMap<>();
    private final Map<Module, Animation> hoverAnimations = new HashMap<>();
    private final Map<Module, Animation> expandAnimations = new HashMap<>();
    private final Map<ModuleCategory, Animation> categoryHoverAnimations = new HashMap<>();
    private final Map<ModuleCategory, Animation> categorySelectionAnimations = new HashMap<>();
    private final Animation categorySelectorAnimation = new Animation(Easing.EASE_OUT_QUINT, 300);

    private final Animation logoSwitchAnimation = new Animation(Easing.EASE_IN_OUT_QUAD, 1200);
    private long lastLogoSwitchTime = System.currentTimeMillis();
    private boolean logoState = false;

    @Override
    protected void init() {
        super.init();
        closing = false;
        openAnimation.reset();
        scroller.getAnimation().reset();
    }

    @Override
    public void doRender(ImDrawList draw, DrawContext context, int mouseX, int mouseY, float delta) {
        final boolean bloom = mouseX == -1 && mouseY == -1;
        if (!bloom) {
            openAnimation.run(closing ? 0 : 1);

            if (closing && openAnimation.isFinished()) {
                mc.setScreen(null);
                OpalClient.getInstance().getModuleRepository().getModule(ClickGUIModule.class).setEnabled(false);
                return;
            }
        }

        final float animationValue = openAnimation.getValue();

        this.width = 550;
        this.height = 380;
        this.x = (mc.getWindow().getScaledWidth() - width) / 2;
        this.y = (mc.getWindow().getScaledHeight() - height) / 2;

        final int mark = Draw.mark(draw);

        final Pair<Integer, Integer> themeColors = ColorUtility.getClientTheme();
        final int themePrimary = ColorUtility.applyOpacity(themeColors.first, 1.0F);
        final int themeSecondary = ColorUtility.applyOpacity(themeColors.second, 1.0F);
        final long tod = mc.world != null ? mc.world.getTimeOfDay() : 0L;
        final boolean isNight = mc.world != null && ((tod % 24000L) >= 12000L && (tod % 24000L) <= 24000L);
        final int baseTextColor = isNight ? 0xFFFFFFFF : 0xFF000000;

        if (!bloom) {
            Draw.softShadow(draw, x, y, width, height, 12, 35, 4, ColorUtility.applyOpacity(0x000000, 0.45F));
        }
        Effects.blur(draw, x, y, x + width, y + height, 12);
        final float containerAlpha = 0.18F;
        Draw.gradient(draw, x, y, width, height, 12, ColorUtility.applyOpacity(themeColors.first, containerAlpha), ColorUtility.applyOpacity(themeColors.second, containerAlpha), 0);

        final float sidebarWidth = 130;
        final float sidebarAlpha = 0.12F;
        Effects.blur(draw, x, y, x + sidebarWidth, y + height, 12, SIDEBAR_CORNERS, 1);
        Draw.gradient(draw, x, y, sidebarWidth, height, 12, 0, 0, 12, ColorUtility.applyOpacity(themeColors.first, sidebarAlpha), ColorUtility.applyOpacity(themeColors.second, sidebarAlpha), 90);

        if (!bloom) {
            if (System.currentTimeMillis() - lastLogoSwitchTime > 4000) {
                logoState = !logoState;
                lastLogoSwitchTime = System.currentTimeMillis();
            }
            logoSwitchAnimation.run(logoState ? 1 : 0);
        }

        final float logoSwitchValue = logoSwitchAnimation.getValue();
        final float sidebarCenterX = x + sidebarWidth / 2f;
        final float logoY = y + 30;
        final float logoMaxRevealWidth = 70;
        final float logoDrawSize = 24;
        final float cursorX = sidebarCenterX - (logoMaxRevealWidth / 2f) + (logoMaxRevealWidth * logoSwitchValue);

        Draw.clip(draw, cursorX, logoY - 15, logoMaxRevealWidth - (logoMaxRevealWidth * logoSwitchValue), 30);
        drawUitemsText(draw, sidebarCenterX, logoY, 15, bloom, themeColors);
        Draw.unclip(draw);

        Draw.clip(draw, sidebarCenterX - (logoMaxRevealWidth / 2f), logoY - 15, logoMaxRevealWidth * logoSwitchValue, 30);
        drawUitemsLogo(draw, sidebarCenterX - logoDrawSize / 2f, logoY - 12, logoDrawSize, themeColors.first, themeColors.second);
        Draw.unclip(draw);

        if (!bloom) {
            float cursorAlpha = 0;
            if (logoSwitchValue > 0.0F && logoSwitchValue < 0.2F) {
                cursorAlpha = logoSwitchValue / 0.2F;
            } else if (logoSwitchValue >= 0.2F && logoSwitchValue <= 0.8F) {
                cursorAlpha = 1.0F;
            } else if (logoSwitchValue > 0.8F && logoSwitchValue < 1.0F) {
                cursorAlpha = (1.0F - logoSwitchValue) / 0.2F;
            }
            if (cursorAlpha > 0) {
                Draw.rounded(draw, cursorX - 1.0F, logoY - 12, 2.0F, 24, 1.0F, ColorUtility.applyOpacity(themePrimary, cursorAlpha));
            }
        }

        float categoryY = y + 55;
        final float mX = mouseX();
        final float mY = mouseY();

        if (!bloom) {
            categorySelectorAnimation.run(selectedCategory.ordinal());
        }
        final float selectorY = y + 55 + categorySelectorAnimation.getValue() * 38;

        Effects.blur(draw, x + 10, selectorY, x + sidebarWidth - 10, selectorY + 32, 8);
        if (bloom) {
            final float bloomAlpha = 0.22F;
            Draw.gradient(draw, x + 8F, selectorY - 2.0F, sidebarWidth - 16, 36, 10,
                    ColorUtility.applyOpacity(themeColors.first, bloomAlpha * 0.7F), ColorUtility.applyOpacity(themeColors.second, bloomAlpha * 0.7F), 0);
            Draw.outline(draw, x + 10, selectorY, sidebarWidth - 20, 32, 8, 1.0F, ColorUtility.applyOpacity(themeColors.first, bloomAlpha));
        } else {
            final float selAlpha = 0.22F;
            Draw.rounded(draw, x + 10, selectorY, sidebarWidth - 20, 32, 8, ColorUtility.applyOpacity(0xFFFFFFFF, 0.08F));
            Draw.gradient(draw, x + 10, selectorY, sidebarWidth - 20, 32, 8, ColorUtility.applyOpacity(themeColors.first, selAlpha), ColorUtility.applyOpacity(themeColors.second, selAlpha), 0);
            Draw.outline(draw, x + 10, selectorY, sidebarWidth - 20, 32, 8, 0.8F, ColorUtility.applyOpacity(themeColors.first, 0.15F));
            Draw.gradient(draw, x + 14, selectorY + 8, 3, 16, 1.5F, themePrimary, themeSecondary, 90);
        }

        for (ModuleCategory category : ModuleCategory.VALUES) {
            final boolean hovered = HoverUtility.isHovering(x + 10, categoryY, sidebarWidth - 20, 32, mX, mY);
            final boolean selected = category == selectedCategory;

            final Animation catHoverAnim = categoryHoverAnimations.computeIfAbsent(category, c -> new Animation(Easing.EASE_OUT_QUAD, 180));
            final Animation catSelectAnim = categorySelectionAnimations.computeIfAbsent(category, c -> new Animation(Easing.EASE_OUT_QUAD, 250));
            if (!bloom) {
                catHoverAnim.run(hovered ? 1 : 0);
                catSelectAnim.run(selected ? 1 : 0);
            }
            final float chv = catHoverAnim.getValue();
            final float csv = catSelectAnim.getValue();

            final float currentCategoryY = categoryY - 1.5F * chv;

            if (bloom) {
                if (chv > 0.001F) {
                    Draw.outline(draw, x + 10, currentCategoryY, sidebarWidth - 20, 32, 8, 0.8F, ColorUtility.applyOpacity(themeColors.first, 0.06F * chv));
                }
            } else if (!selected && chv > 0.001F) {
                Draw.rounded(draw, x + 10, currentCategoryY, sidebarWidth - 20, 32, 8, ColorUtility.applyOpacity(0xFFFFFFFF, 0.05F * chv));
                Draw.outline(draw, x + 10, currentCategoryY, sidebarWidth - 20, 32, 8, 0.5F, ColorUtility.applyOpacity(0xFFFFFFFF, 0.12F * chv));
            }

            final Font categoryFont = csv > 0.5F ? Font.PRODUCT_SANS_BOLD : Font.PRODUCT_SANS_MEDIUM;
            if (isNight) {
                final int glow = ColorUtility.applyOpacity(-1, (bloom ? 0.35F : 0.28F) * (0.7F + 0.3F * csv));
                halo(draw, categoryFont, category.getName(), x + 44, currentCategoryY + 17, 8.5F, glow, 0.5F);
                halo(draw, Font.MATERIAL_ICONS_OUTLINED, category.getIcon(), x + 22, currentCategoryY + 16, 11, glow, 0.5F);
            }

            final float bloomAlpha = 0.15F * csv + 0.1F * chv;
            final int iconTargetColor = ColorUtility.interpolateColorsBackAndForth(10, 0, themeColors.first, themeColors.second);
            Text.draw(draw, Font.MATERIAL_ICONS_OUTLINED, category.getIcon(), x + 22, currentCategoryY + 16, 11,
                    bloom ? ColorUtility.applyOpacity(iconTargetColor, bloomAlpha) : ColorUtility.interpolateColors(baseTextColor, iconTargetColor, csv), LEFT_MIDDLE);

            final String name = category.getName();
            float offset = 0;
            for (int i = 0; i < name.length(); i++) {
                final String character = String.valueOf(name.charAt(i));
                final int charTargetColor = ColorUtility.interpolateColorsBackAndForth(10, i * 15, themeColors.first, themeColors.second);
                Text.draw(draw, categoryFont, character, x + 44 + offset, currentCategoryY + 17, 8.5F,
                        bloom ? ColorUtility.applyOpacity(charTargetColor, bloomAlpha) : ColorUtility.interpolateColors(baseTextColor, charTargetColor, csv), LEFT_MIDDLE);
                offset += Text.width(categoryFont, character, 8.5F);
            }

            categoryY += 38;
        }

        final float modulesX = x + sidebarWidth + 20;
        final float modulesY = y + 20;
        final float modulesWidth = width - sidebarWidth - 40;
        final float modulesHeight = height - 40;

        final Font headerFont = Font.PRODUCT_SANS_BOLD;
        final String headerName = selectedCategory.getName();
        if (isNight) {
            halo(draw, headerFont, headerName, modulesX, modulesY + 5, 12, ColorUtility.applyOpacity(-1, 0.32F), 0.6F);
        }
        float hOffset = 0;
        for (int i = 0; i < headerName.length(); i++) {
            final String character = String.valueOf(headerName.charAt(i));
            final int charGradientColor = ColorUtility.interpolateColorsBackAndForth(10, i * 15, themeColors.first, themeColors.second);
            Text.draw(draw, headerFont, character, modulesX + hOffset, modulesY + 5, 12,
                    bloom ? ColorUtility.applyOpacity(charGradientColor, 0.45F) : charGradientColor, LEFT_MIDDLE);
            hOffset += Text.width(headerFont, character, 12);
        }

        Draw.clip(draw, modulesX - 5, modulesY + 25, modulesWidth + 10, modulesHeight - 25);
        final List<Module> modules = new ArrayList<>(OpalClient.getInstance().getModuleRepository().getModulesInCategory(selectedCategory));
        float currentModuleY = modulesY + 35 + scroller.getAnimation().getValue();
        final float clipTop = modulesY + 25;
        final float clipBottom = modulesY + modulesHeight;

        for (Module module : modules) {
            final boolean hovered = HoverUtility.isHovering(modulesX + 5, currentModuleY, modulesWidth - 10, 40, mX, mY);
            final boolean expanded = expandedModules.getOrDefault(module, false);

            final Animation expandAnim = expandAnimations.computeIfAbsent(module, m -> new Animation(Easing.EASE_OUT_QUINT, 350));
            if (!bloom) {
                expandAnim.run(expanded ? 1 : 0);
            }
            final float ev = expandAnim.getValue();

            final float moduleHeight = 40 + (calculateModuleHeight(module) - 45) * ev;
            final Animation hoverAnim = hoverAnimations.computeIfAbsent(module, m -> new Animation(Easing.EASE_OUT_QUAD, 180));
            if (!bloom) {
                hoverAnim.run(hovered ? 1 : 0);
            }
            final float hv = hoverAnim.getValue();

            final float cardX = modulesX + 5;
            final float cardWidth = modulesWidth - 10;
            final float cardY = currentModuleY + hv * -4.0F;

            if (cardY > clipBottom || cardY + moduleHeight < clipTop) {
                currentModuleY += moduleHeight + 14;
                continue;
            }

            if (bloom) {
                if (module.isEnabled() || hv > 0.01F) {
                    final float bloomAlpha = module.isEnabled() ? 0.22F : 0.08F * hv;
                    final float spread = module.isEnabled() ? 1.5F : 1.0F;
                    Draw.gradient(draw, cardX - spread, cardY - spread, cardWidth + spread * 2, moduleHeight + spread * 2, 8 + spread,
                            ColorUtility.applyOpacity(themeColors.first, bloomAlpha * 0.6F), ColorUtility.applyOpacity(themeColors.second, bloomAlpha * 0.6F), 0);
                    Draw.outline(draw, cardX, cardY, cardWidth, moduleHeight, 8, 0.8F, ColorUtility.applyOpacity(themeColors.first, bloomAlpha));
                }
            } else if (module.isEnabled()) {
                Draw.rounded(draw, cardX, cardY, cardWidth, moduleHeight, 8, 0xFF1A1A1A);
                Effects.blur(draw, cardX, cardY, cardX + cardWidth, cardY + moduleHeight, 8);
                final long now = System.currentTimeMillis();
                final float t = (float) ((now % 4000L) / 4000.0);
                final int a1 = (int) (90 + 50 * Math.sin(t * Math.PI * 2));
                final int a2 = (int) (70 + 60 * Math.sin((t + 0.25F) * Math.PI * 2));
                final int c1 = ColorUtility.applyOpacity(themeColors.first, Math.max(0, Math.min(255, a1)));
                final int c2 = ColorUtility.applyOpacity(themeColors.second, Math.max(0, Math.min(255, a2)));

                Draw.gradient(draw, cardX, cardY, cardWidth, moduleHeight, 8, c1, c2, 0);
                Draw.gradient(draw, cardX, cardY, cardWidth, moduleHeight, 8, c2, c1, 0);
                Draw.gradient(draw, cardX, cardY, cardWidth, moduleHeight, 8,
                        ColorUtility.applyOpacity(0xFFFFFFFF, 0.08F), ColorUtility.applyOpacity(0x00000000, 0.08F), 90);
                Draw.outline(draw, cardX, cardY, cardWidth, moduleHeight, 8, 1.2F, ColorUtility.applyOpacity(themeColors.first, (0.3F + hv * 0.4F)));
                Draw.outline(draw, cardX + 0.5F, cardY + 0.5F, cardWidth - 1, moduleHeight - 1, 8, 0.5F, ColorUtility.applyOpacity(0xFFFFFFFF, (0.12F + 0.08F * hv)));
            } else {
                Effects.blur(draw, cardX, cardY, cardX + cardWidth, cardY + moduleHeight, 8);
                final float cardAlpha = (0.28F + hv * 0.15F);
                Draw.gradient(draw, cardX, cardY, cardWidth, moduleHeight, 8,
                        ColorUtility.applyOpacity(themeColors.first, cardAlpha), ColorUtility.applyOpacity(themeColors.second, cardAlpha), 0);
                Draw.gradient(draw, cardX, cardY, cardWidth, moduleHeight, 8,
                        ColorUtility.applyOpacity(0xFFFFFFFF, 0.05F), ColorUtility.applyOpacity(0x00000000, 0.05F), 90);
                Draw.outline(draw, cardX, cardY, cardWidth, moduleHeight, 8, 1.2F, ColorUtility.applyOpacity(themeColors.first, (0.15F + hv * 0.45F)));
                Draw.outline(draw, cardX + 0.5F, cardY + 0.5F, cardWidth - 1, moduleHeight - 1, 8, 0.5F, ColorUtility.applyOpacity(0xFFFFFFFF, (0.08F + 0.08F * hv)));
            }

            final Font nameFont = module.isEnabled() ? Font.PRODUCT_SANS_BOLD : Font.PRODUCT_SANS_MEDIUM;
            if (isNight) {
                final int glow = ColorUtility.applyOpacity(-1, 0.28F);
                halo(draw, nameFont, module.getName(), cardX + 15, cardY + 14, 9, glow, 0.5F);
                halo(draw, Font.PRODUCT_SANS_REGULAR, module.getDescription(), cardX + 15, cardY + 28, 7, glow, 0.4F);
            }
            final int textColor = bloom ? ColorUtility.applyOpacity(themeColors.first, module.isEnabled() ? 0.45F : 0.18F * hv) : baseTextColor;
            Text.draw(draw, nameFont, module.getName(), cardX + 15, cardY + 14, 9, textColor, LEFT_MIDDLE);
            Text.draw(draw, Font.PRODUCT_SANS_REGULAR, module.getDescription(), cardX + 15, cardY + 28, 7, textColor, LEFT_MIDDLE);

            if (!module.getPropertyList().isEmpty()) {
                final String icon = ev > 0.5F ? COLLAPSE : EXPAND;
                if (isNight) {
                    halo(draw, Font.MATERIAL_ICONS_OUTLINED, icon, cardX + cardWidth - 25, cardY + 20, 10, ColorUtility.applyOpacity(-1, 0.28F), 0.4F);
                }
                final int iconColor = bloom ? ColorUtility.applyOpacity(themeColors.first, module.isEnabled() || hv > 0.01F ? 0.45F : 0.15F) : baseTextColor;
                Text.draw(draw, Font.MATERIAL_ICONS_OUTLINED, icon, cardX + cardWidth - 25, cardY + 20, 10, iconColor, LEFT_MIDDLE);
            }

            if (!bloom && ev > 0.001F) {
                final int propertiesMark = Draw.mark(draw);
                renderProperties(draw, context, module, cardX + 10, cardY + 45, cardWidth - 20, mouseX, mouseY, delta);
                Draw.fade(draw, propertiesMark, ev);
            }

            currentModuleY += moduleHeight + 14;
        }
        Draw.unclip(draw);

        if (!bloom) {
            final float totalHeight = calculateTotalHeight(modules);
            scroller.onScroll(Math.max(0, totalHeight - (modulesHeight - 35)));
        }

        Draw.fade(draw, mark, animationValue);
    }

    private static void halo(ImDrawList draw, Font font, String text, float x, float y, float size, int color, float spread) {
        Text.draw(draw, font, text, x - spread, y, size, color, LEFT_MIDDLE);
        Text.draw(draw, font, text, x + spread, y, size, color, LEFT_MIDDLE);
        Text.draw(draw, font, text, x, y - spread, size, color, LEFT_MIDDLE);
        Text.draw(draw, font, text, x, y + spread, size, color, LEFT_MIDDLE);
    }

    private static float mouseX() {
        return (float) (mc.mouse.getX() * (double) mc.getWindow().getScaledWidth() / (double) mc.getWindow().getFramebufferWidth());
    }

    private static float mouseY() {
        return (float) (mc.mouse.getY() * (double) mc.getWindow().getScaledHeight() / (double) mc.getWindow().getFramebufferHeight());
    }

    private float calculateModuleHeight(Module module) {
        float height = 45;
        List<PropertyPanel<?>> panels = getPropertyPanels(module);
        for (PropertyPanel<?> panel : panels) {
            if (!panel.isHidden()) {
                height += panel.getHeight();
            }
        }
        return height + 5;
    }

    private float calculateTotalHeight(List<Module> modules) {
        float total = 0;
        for (Module module : modules) {
            final Animation expandAnim = expandAnimations.get(module);
            final float ev = expandAnim != null ? expandAnim.getValue() : (expandedModules.getOrDefault(module, false) ? 1.0F : 0.0F);
            total += (40 + (calculateModuleHeight(module) - 45) * ev) + 14;
        }
        return total;
    }

    private List<PropertyPanel<?>> getPropertyPanels(Module module) {
        return propertyPanels.computeIfAbsent(module, m -> {
            List<PropertyPanel<?>> panels = new ArrayList<>();
            for (Property<?> property : m.getPropertyList()) {
                PropertyPanel<?> panel = property.createClickGUIComponent();
                if (panel != null) {
                    panels.add(panel);
                }
            }
            return panels;
        });
    }

    private void renderProperties(ImDrawList draw, DrawContext context, Module module, float x, float y, float width, int mouseX, int mouseY, float delta) {
        PropertyPanel.modernStyle = true;
        List<PropertyPanel<?>> panels = getPropertyPanels(module);
        float currentY = y;
        for (PropertyPanel<?> panel : panels) {
            if (panel.isHidden()) continue;
            panel.setX(x);
            panel.setY(currentY);
            panel.setWidth(width);
            panel.render(draw, context, mouseX, mouseY, delta);
            currentY += panel.getHeight();
        }
        PropertyPanel.modernStyle = false;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        float sidebarWidth = 130;
        float categoryY = y + 55;

        for (ModuleCategory category : ModuleCategory.VALUES) {
            if (HoverUtility.isHovering(x + 10, categoryY, sidebarWidth - 20, 32, mouseX, mouseY)) {
                if (selectedCategory != category) {
                    selectedCategory = category;
                    scroller.getAnimation().reset();
                }
                return true;
            }
            categoryY += 38;
        }

        float modulesX = x + sidebarWidth + 20;
        float modulesY = y + 20;
        float modulesWidth = width - sidebarWidth - 40;
        float modulesHeight = height - 40;

        if (!HoverUtility.isHovering(modulesX - 5, modulesY + 25, modulesWidth + 10, modulesHeight - 25, mouseX, mouseY)) {
            return super.mouseClicked(click, doubled);
        }

        List<Module> modules = new ArrayList<>(OpalClient.getInstance().getModuleRepository().getModulesInCategory(selectedCategory));
        float currentModuleY = modulesY + 35 + scroller.getAnimation().getValue();

        for (Module module : modules) {
            boolean expanded = expandedModules.getOrDefault(module, false);
            float moduleHeight = expanded ? calculateModuleHeight(module) : 40;
            float headerHeight = 40;
            final Animation hoverAnim = hoverAnimations.computeIfAbsent(module, m -> new Animation(Easing.EASE_OUT_QUAD, 180));
            final float hv = hoverAnim.getValue();
            final float lift = hv * -4.0F;
            final float cardX = modulesX + 5;
            final float cardY = currentModuleY + lift;
            final float cardWidth = modulesWidth - 10;

            if (HoverUtility.isHovering(cardX, cardY, cardWidth, headerHeight, mouseX, mouseY)) {
                if (button == 0) {
                    module.toggle();
                } else if (button == 1 && !module.getPropertyList().isEmpty()) {
                    expandedModules.put(module, !expanded);
                }
                return true;
            }

            if (expanded && HoverUtility.isHovering(cardX + 10, cardY + 45, cardWidth - 20, moduleHeight - 45, mouseX, mouseY)) {
                getPropertyPanels(module).forEach(p -> p.mouseClicked(mouseX, mouseY, button));
                return true;
            }

            currentModuleY += moduleHeight + 14;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float sidebarWidth = 130;
        float modulesX = x + sidebarWidth + 20;
        float modulesY = y + 20;
        float modulesWidth = width - sidebarWidth - 40;
        float modulesHeight = height - 40;

        if (HoverUtility.isHovering(modulesX, modulesY, modulesWidth, modulesHeight, mouseX, mouseY)) {
            List<Module> modules = new ArrayList<>(OpalClient.getInstance().getModuleRepository().getModulesInCategory(selectedCategory));
            float totalHeight = calculateTotalHeight(modules);
            scroller.addScroll(verticalAmount, Math.max(0, totalHeight - (modulesHeight - 35)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        int keyCode = keyInput.key();
        int modifiers = keyInput.modifiers();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }

        wtf.uitems.utility.KeyInput myKeyInput = new wtf.uitems.utility.KeyInput(keyCode, modifiers);
        propertyPanels.values().forEach(panels -> panels.forEach(p -> p.keyPressed(myKeyInput)));

        return super.keyPressed(keyInput);
    }

    @Override
    public boolean charTyped(CharInput charInput) {
        propertyPanels.values().forEach(panels -> panels.forEach(p -> p.charTyped((char) charInput.codepoint(), charInput.modifiers())));
        return super.charTyped(charInput);
    }

    @Override
    public void close() {
        if (selectingBind) return;

        closing = true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        propertyPanels.values().forEach(panels -> panels.forEach(p -> p.mouseReleased(click.x(), click.y(), click.button())));
        return super.mouseReleased(click);
    }

    private void drawUitemsLogo(ImDrawList draw, float x, float y, float size, int color1, int color2) {
        float padding = size * 0.15f;
        float innerSize = size - padding * 2;
        float strokeWidth = size * 0.12f;

        Draw.gradient(draw, x + padding, y + padding, innerSize, innerSize,
                0, 0, innerSize / 2f, innerSize / 2f, color1, color2, 0);

        float maskRadius = (innerSize - strokeWidth * 2) / 2.2f;
        Draw.rounded(draw, x + padding + strokeWidth, y + padding, innerSize - strokeWidth * 2, innerSize - strokeWidth,
                0, 0, maskRadius, maskRadius, ColorUtility.applyOpacity(0xFF090909, 0.45F));
    }

    private void drawUitemsText(ImDrawList draw, float x, float y, float size, boolean bloom, Pair<Integer, Integer> themeColors) {
        final Font logoFont = Font.PRODUCT_SANS_BOLD;
        final String name = "Uitems";
        final float drawX = x - Text.width(logoFont, name, size) / 2f;
        float offset = 0;
        for (int i = 0; i < name.length(); i++) {
            final String character = String.valueOf(name.charAt(i));
            final int charColor = ColorUtility.interpolateColorsBackAndForth(10, i * 20, themeColors.first, themeColors.second);
            Text.draw(draw, logoFont, character, drawX + offset, y, size, bloom ? ColorUtility.applyOpacity(charColor, 0.45F) : charColor, LEFT_MIDDLE);
            offset += Text.width(logoFont, character, size);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
