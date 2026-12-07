package wtf.uitems.client.renderer.post;

import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.jetbrains.annotations.Nullable;

final class Target {
    private final String name;
    private @Nullable Framebuffer target;

    Target(String name) {
        this.name = name;
    }

    Framebuffer ensure(int width, int height) {
        Framebuffer current = target;
        if (current == null) {
            current = new SimpleFramebuffer(name, width, height, false);
            current.setFilter(FilterMode.LINEAR);
            target = current;
        } else if (current.textureWidth != width || current.textureHeight != height) {
            current.resize(width, height);
            current.setFilter(FilterMode.LINEAR);
        }
        return current;
    }

    void close() {
        if (target != null) target.delete();
        target = null;
    }
}
