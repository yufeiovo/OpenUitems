package wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland;

import com.google.common.collect.Lists;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland.preset.DefaultIsland;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.event.EventDispatcher;
import wtf.uitems.event.impl.client.ModuleToggleEvent;
import wtf.uitems.event.subscriber.IEventSubscriber;
import wtf.uitems.event.subscriber.Subscribe;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.Collections;
import java.util.List;

import static wtf.uitems.client.Constants.mc;

public final class DynamicIslandElement implements IOverlayElement, IEventSubscriber {

    private static final List<IslandTrigger> ACTIVE_TRIGGERS = Lists.newArrayList();
    private final HUDModule module;

    public DynamicIslandElement(HUDModule module) {
        this.module = module;
        addTrigger(new DefaultIsland(module));
        EventDispatcher.subscribe(this);
    }

    private boolean positioned;

    @Override
    public void render(ImDrawList draw, DrawContext context, float delta) {
        if (SORTING_DIRTY) {
            this.sort();
        }

        final IslandTrigger trigger = this.getDecidingTrigger();
        final boolean custom;
        float width = trigger.getIslandWidth(), height = trigger.getIslandHeight();
        float x, y;
        if (trigger instanceof CustomIslandTrigger customTrigger) {
            x = customTrigger.getIslandX();
            y = customTrigger.getIslandY();
            custom = true;
        } else {
            x = this.module.isDynamicIslandLeftAligned() ? 4 : (mc.getWindow().getScaledWidth() - width) / 2.0F;
            y = this.module.isDynamicIslandLeftAligned() ? 6 : 10;
            custom = false;
        }

        this.updateAnimations(x, y, width, height);

        final float animatedX = this.xAnimation.getValue(), animatedY = this.yAnimation.getValue();
        final float animatedWidth = Math.max(0F, this.widthAnimation.getValue());
        final float animatedHeight = Math.max(0F, this.heightAnimation.getValue());

        final float progress = Math.min(1, this.heightAnimation.getProgress());

        final long glow = Effects.beginBloom(draw);
        if (custom) {
            trigger.renderIsland(draw, context, animatedX, animatedY, animatedWidth, animatedHeight, progress);
        } else {
            this.renderIslandBackground(draw, animatedX, animatedY, animatedWidth, animatedHeight);

            final int mark = Draw.mark(draw);
            Draw.clip(draw, animatedX, animatedY, animatedWidth, animatedHeight);
            trigger.renderIsland(draw, context, animatedX, animatedY, animatedWidth, animatedHeight, progress);
            Draw.unclip(draw);
            if (!(trigger instanceof DefaultIsland)) {
                Draw.fade(draw, mark, progress);
            }
        }
        Effects.endBloom(draw, glow);
    }

    @Override
    public void onResize() {
        this.positioned = false;
    }

    @Subscribe
    public void onModuleToggle(ModuleToggleEvent event) {
        if (event.getModule() instanceof IslandTrigger trigger) {
            if (event.isEnabled()) {
                addTrigger(trigger);
            } else {
                removeTrigger(trigger);
            }
        }
    }

    public static void addTrigger(IslandTrigger trigger) {
        if (!ACTIVE_TRIGGERS.contains(trigger)) {
            ACTIVE_TRIGGERS.add(trigger);
            SORTING_DIRTY = true;
        }
    }

    public static void removeTrigger(IslandTrigger trigger) {
        if (ACTIVE_TRIGGERS.remove(trigger)) {
            SORTING_DIRTY = true;
        }
    }

    private static boolean SORTING_DIRTY;

    private void sort() {
        Collections.sort(ACTIVE_TRIGGERS);
        SORTING_DIRTY = false;
    }

    private void updateAnimations(float x, float y, float width, float height) {
        if (!this.positioned) {
            this.xAnimation.setValue(x);
            this.yAnimation.setValue(y);

            this.widthAnimation.setValue(width);
            this.heightAnimation.setValue(height);

            this.positioned = true;
        }

        this.xAnimation.run(x);
        this.yAnimation.run(y);

        this.widthAnimation.run(width);
        this.heightAnimation.run(height);
    }

    public void renderIslandBackground(ImDrawList draw, float x, float y, float width, float height) {
        final float innerWidth = Math.max(0F, width - 2F);
        final float innerHeight = Math.max(0F, height - 2F);
        module.panel(draw, x + 1, y + 1, innerWidth, innerHeight, 13);
    }

    private final Animation xAnimation = new Animation(Easing.DYNAMIC_ISLAND, 250);
    private final Animation yAnimation = new Animation(Easing.DYNAMIC_ISLAND, 250);

    private final Animation widthAnimation = new Animation(Easing.DYNAMIC_ISLAND, 250);
    private final Animation heightAnimation = new Animation(Easing.DYNAMIC_ISLAND, 250);

    public boolean isAnimationFinished() {
        return this.xAnimation.isFinished();
    }

    public float getAnimatedX() {
        return this.xAnimation.getValue();
    }

    public float getAnimatedY() {
        return this.yAnimation.getValue();
    }

    public float getAnimatedWidth() {
        return this.widthAnimation.getValue();
    }

    public float getAnimatedHeight() {
        return this.heightAnimation.getValue();
    }

    @Override
    public boolean isActive() {
        return this.module.isDynamicIslandEnabled() && !(this.getDecidingTrigger() instanceof CustomIslandTrigger);
    }

    private IslandTrigger getDecidingTrigger() {
        for (IslandTrigger trigger : ACTIVE_TRIGGERS) {
            if (trigger.isIslandVisible()) {
                return trigger;
            }
        }
        for (IslandTrigger trigger : ACTIVE_TRIGGERS) {
            if (!(trigger instanceof CustomIslandTrigger)) {
                return trigger;
            }
        }
        return ACTIVE_TRIGGERS.getFirst();
    }
}
