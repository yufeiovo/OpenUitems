package wtf.uitems.client.feature.module.impl.visual.overlay;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;

public interface IOverlayElement {

    void render(ImDrawList draw, DrawContext context, float delta);

    default void onResize() {
    }

    default void tick() {
    }

    default void onDisable() {
    }

    default boolean isActive() {
        return true;
    }

    default boolean isBloom() {
        return true;
    }
}
