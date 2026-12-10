package wtf.uitems.client.renderer.imgui;

import imgui.ImFont;
import imgui.ImFontAtlas;
import imgui.ImFontConfig;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public enum Font {
    PRODUCT_SANS_REGULAR("productsans-regular"),
    PRODUCT_SANS_MEDIUM("productsans-medium"),
    PRODUCT_SANS_BOLD("productsans-bold"),
    MIFONT("Mifont"),
    TENACITY_BOLD("tenacity-bold"),
    INTER_REGULAR("inter-regular"),
    INTER_BOLD("inter-bold"),
    MATERIAL_ICONS("materialicons-regular"),
    MATERIAL_ICONS_OUTLINED("materialicons-outlined");

    private final String file;
    private ImFont font;
    private int up;
    private int down;
    private float ascent;
    private float descent;

    Font(String file) {
        this.file = file;
    }

    ImFont im() {
        return font;
    }

    float ascent() {
        return ascent;
    }

    float descent() {
        return descent;
    }

    float align(int align, float pixels) {
        if ((align & Text.TOP) != 0) return ascent * pixels;
        if ((align & Text.MIDDLE) != 0) return (ascent - descent) / 2.0F * pixels;
        if ((align & Text.BOTTOM) != 0) return -descent * pixels;
        return 0;
    }

    float baseline(float pixels) {
        float baked = (float) (int) (pixels + 0.5F);
        float layout = 1.0F / (float) (up - down) * baked;
        return (float) Math.ceil(up * layout) * (pixels / baked);
    }

    static void load(ImFontAtlas atlas) {
        ImFontConfig config = new ImFontConfig();
        config.setOversampleH(1);
        config.setOversampleV(1);
        config.setPixelSnapH(true);
        Path dir = null;
        try {
            dir = Files.createTempDirectory("uitems-fonts");
            for (Font value : values()) {
                byte[] data = read(value.file);
                Path file = dir.resolve(value.file + ".ttf");
                Files.write(file, data);
                value.font = atlas.addFontFromFileTTF(file.toString(), 16, config);
                value.metrics(data);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            config.destroy();
            if (dir != null) delete(dir);
        }
    }

    private static void delete(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.toList()) Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        } catch (IOException exception) {
            dir.toFile().deleteOnExit();
        }
    }

    private void metrics(byte[] data) {
        ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int tables = buffer.getShort(4) & 0xFFFF;
        for (int i = 0; i < tables; i++) {
            int record = 12 + i * 16;
            if (buffer.getInt(record) != 0x68686561) continue;
            int offset = buffer.getInt(record + 8);
            up = buffer.getShort(offset + 4);
            down = buffer.getShort(offset + 6);
            ascent = (float) up / (float) (up - down);
            descent = -(float) down / (float) (up - down);
            return;
        }
        throw new IllegalStateException("Font " + file + " has no hhea table");
    }

    private static byte[] read(String name) {
        try (InputStream stream = Font.class.getResourceAsStream("/assets/uitems/fonts/" + name + ".ttf")) {
            if (stream == null) throw new IOException("Missing font " + name);
            return stream.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
