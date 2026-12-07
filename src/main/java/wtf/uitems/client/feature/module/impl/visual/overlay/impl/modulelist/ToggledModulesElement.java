package wtf.uitems.client.feature.module.impl.visual.overlay.impl.modulelist;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.module.Module;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.renderer.imgui.Colors;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Natives;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static wtf.uitems.client.Constants.mc;

public final class ToggledModulesElement implements IOverlayElement {

    private final ToggledSettings settings;
    private final Animation outlineHeightAnimation = new Animation(Easing.EASE_OUT_EXPO, 240);
    private boolean outlineTransitionPending;

    public ToggledModulesElement(final HUDModule module) {
        this.settings = new ToggledSettings(module);
    }

    private List<ModuleElement> moduleList = new ArrayList<>(), visibleList = new ArrayList<>();

    public void initialize() {
        Collection<Module> moduleList = OpalClient.getInstance().getModuleRepository().getModules();
        this.moduleList = new ArrayList<>(moduleList.size());
        this.visibleList = new ArrayList<>(moduleList.size());
        moduleList.forEach(m -> this.moduleList.add(new ModuleElement(this.settings, m)));
        this.tick();
        this.sort();
        this.markSortingDirty();
    }

    public float getTotalHeight() {
        float height = 0;
        for (final ModuleElement element : this.visibleList) {
            final Animation heightAnimation = element.getHeightAnimation();
            if (heightAnimation != null) {
                height += element.getOffset() * heightAnimation.getValue();
            }
        }
        return height * this.settings.getScale();
    }

    public ToggledSettings getSettings() {
        return this.settings;
    }

    private boolean sortingDirty;

    public void markSortingDirty() {
        this.sortingDirty = true;
    }

    private void sort() {
        Collections.sort(this.moduleList);
        this.sortingDirty = false;
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        if (this.sortingDirty) {
            this.sort();
        }

        final var screenPosition = this.settings.getScreenPosition();
        float maxWidth = 0;
        for (final ModuleElement element : this.visibleList) {
            maxWidth = Math.max(maxWidth, element.getWidth() + 6.5F);
        }
        screenPosition.setWidth(maxWidth * this.settings.getScale());
        screenPosition.setHeight(this.getTotalHeight());

        final int mark = Draw.mark(draw);
        final long glow = Effects.beginBloom(draw);
        final int size = this.visibleList.size();
        for (int i = 0; i < size; i++) {
            this.visibleList.get(i).render(draw, context, i);
        }
        Effects.endBloom(draw, glow);
        Draw.zoom(draw, mark, screenPosition.getScaledX() + screenPosition.getWidth(), screenPosition.getScaledY(), this.settings.getScale());

        if (this.settings.getBarMode().getValue() == ToggledSettings.BarMode.OUTLINE) {
            renderOutlinePath(draw);
        }
    }

    private void renderOutlinePath(final ImDrawList draw) {
        final List<OutlineNode> outlineNodes = this.moduleList.stream()
                .filter(ModuleElement::isOutlineVisible)
                .map(element -> new OutlineNode(
                        element.getCurrentRenderX(),
                        element.getCurrentRenderY(),
                        element.getCurrentRenderWidth(),
                        element.getCurrentRenderHeight()
                ))
                .toList();

        if (outlineNodes.isEmpty()) {
            this.outlineHeightAnimation.run(0F);
            return;
        }

        final float horizontalInset = 1.0F;
        final float topInset = 0.0F;
        final float bottomInset = 1.0F;
        final Pair<Integer, Integer> colors = ColorUtility.getClientTheme();
        final OutlineNode first = outlineNodes.getFirst();
        final OutlineNode last = outlineNodes.getLast();
        final float totalWidth = this.settings.getScreenPosition().getWidth() / this.settings.getScale();
        final float listLeft = first.x - horizontalInset;
        final float targetOutlineHeight = (last.y + last.height + bottomInset) - (first.y - topInset);
        this.outlineHeightAnimation.run(Math.max(0F, targetOutlineHeight));
        final float visibleOutlineHeight = this.outlineHeightAnimation.getValue();

        if (visibleOutlineHeight <= 0.5F) {
            return;
        }

        Draw.clip(draw, listLeft - 2F, first.y - topInset - 2F, totalWidth + 4F, visibleOutlineHeight + 4F);
        final int mark = Draw.mark(draw);
        draw.pathClear();
        for (int i = 0; i < outlineNodes.size(); i++) {
            final OutlineNode current = outlineNodes.get(i);
            final float x = current.x - horizontalInset + 0.5F;
            final float y = current.y - topInset;
            final float width = current.width + horizontalInset;
            final float height = current.height + topInset + bottomInset;
            final float bottomY = y + height - 1F;
            final float nextWidth = i + 1 < outlineNodes.size() ? outlineNodes.get(i + 1).width : 0F;
            final float exposedBottomWidth = i + 1 < outlineNodes.size()
                    ? Math.max(0F, width - (nextWidth + horizontalInset))
                    : width;

            if (i == 0) {
                draw.pathLineTo(x, y);
            }
            draw.pathLineTo(x, bottomY);
            if (exposedBottomWidth > 0F) {
                draw.pathLineTo(x + exposedBottomWidth, bottomY);
            }
        }
        draw.pathStroke(0xFFFFFFFF, 0, 1F);
        Natives.gradient(draw, mark, listLeft, first.y, listLeft + totalWidth, first.y,
                Colors.im(ColorUtility.applyOpacity(colors.first, 0.85F)), Colors.im(ColorUtility.applyOpacity(colors.second, 0.85F)));
        Draw.unclip(draw);
    }

    private record OutlineNode(float x, float y, float width, float height) {
    }

    @Override
    public void tick() {
        this.visibleList.clear();
        final boolean outlineMode = this.settings.getBarMode().getValue() == ToggledSettings.BarMode.OUTLINE;
        final List<ModuleElement> moduleSnapshot = new ArrayList<>(this.moduleList);

        if (!outlineMode) {
            int index = 0;
            boolean requiresResort = false;
            for (final ModuleElement element : moduleSnapshot) {
                final boolean visible = element.isModuleVisible();
                if (element.tick(index, visible)) {
                    requiresResort = true;
                }
                if (element.isVisible()) {
                    this.visibleList.add(element);
                    if (visible) {
                        index++;
                    }
                }
            }

            this.outlineTransitionPending = false;
            if (requiresResort) {
                this.markSortingDirty();
            }
            return;
        }

        final boolean outlineChanged = outlineMode && this.moduleList.stream().anyMatch(ModuleElement::hasOutlineStateChange);
        if (outlineChanged) {
            this.outlineTransitionPending = true;
        }
        final boolean allowDisplaySync = (!outlineChanged && this.outlineTransitionPending && this.outlineHeightAnimation.isFinished())
                || !this.outlineTransitionPending;

        int displayIndex = 0;
        int outlineIndex = 0;
        boolean requiresResort = false;
        for (final ModuleElement element : moduleSnapshot) {
            if (element.tick(displayIndex, outlineIndex, outlineMode, allowDisplaySync)) {
                requiresResort = true;
            }
            if (element.isDisplayReady()) {
                this.visibleList.add(element);
            }
            if (element.isDisplayVisible()) {
                displayIndex++;
            }
            if (element.isOutlineVisible()) {
                outlineIndex++;
            }
        }

        if (outlineMode && this.outlineTransitionPending && allowDisplaySync
                && this.moduleList.stream().noneMatch(ModuleElement::hasPendingDisplaySync)) {
            this.outlineTransitionPending = false;
        }

        if (requiresResort) {
            this.markSortingDirty();
        }
    }

    @Override
    public boolean isActive() {
        return !mc.getDebugHud().shouldShowDebugHud() && this.settings.isEnabled();
    }
}
