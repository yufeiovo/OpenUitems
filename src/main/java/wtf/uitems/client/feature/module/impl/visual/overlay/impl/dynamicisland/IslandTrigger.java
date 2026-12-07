package wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.NotNull;

public interface IslandTrigger extends Comparable<IslandTrigger> {
    void renderIsland(ImDrawList draw, DrawContext context, float posX, float posY, float width, float height, float progress);

    float getIslandWidth();

    float getIslandHeight();

    default boolean isIslandVisible() {
        return true;
    }

    default int getIslandPriority() {
        return 0;
    }

    @Override
    default int compareTo(@NotNull IslandTrigger o) {
        return Integer.compare(o.getIslandPriority(), getIslandPriority());
    }
}
