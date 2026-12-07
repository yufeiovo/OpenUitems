package wtf.uitems.client.renderer.imgui;

import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static wtf.uitems.client.Constants.mc;

public final class Textures {
    private static final long FIRST = 1L << 40;

    private static final Map<Identifier, Long> ids = new HashMap<>();
    private static final List<Entry> entries = new ArrayList<>();

    private Textures() {
    }

    public static long of(Identifier path) {
        return id(path, false, false);
    }

    public static long smooth(Identifier path) {
        return id(path, true, false);
    }

    public static long upload(Identifier path, NativeImage image, boolean smooth, boolean repeat) {
        mc.getTextureManager().registerTexture(path, new NativeImageBackedTexture(path::toString, image));
        return id(path, smooth, repeat);
    }

    private static long id(Identifier path, boolean smooth, boolean repeat) {
        Long id = ids.get(path);
        if (id != null) return id;
        long next = FIRST + entries.size();
        entries.add(new Entry(path, smooth, repeat));
        ids.put(path, next);
        return next;
    }

    static @Nullable AbstractTexture texture(long id) {
        long index = id - FIRST;
        if (index < 0 || index >= entries.size()) return null;
        Entry entry = entries.get((int) index);
        AbstractTexture texture = mc.getTextureManager().getTexture(entry.path);
        if (texture != entry.configured) {
            if (entry.smooth) texture.setFilter(true, false);
            if (entry.repeat) texture.setClamp(false);
            entry.configured = texture;
        }
        return texture;
    }

    private static final class Entry {
        private final Identifier path;
        private final boolean smooth;
        private final boolean repeat;
        private @Nullable AbstractTexture configured;

        private Entry(Identifier path, boolean smooth, boolean repeat) {
            this.path = path;
            this.smooth = smooth;
            this.repeat = repeat;
        }
    }
}
