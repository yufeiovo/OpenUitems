package wtf.uitems.client.renderer.post;

import com.mojang.blaze3d.systems.RenderPass;

public record Area(float minX, float minY, float maxX, float maxY) {
    public static final Area EMPTY = new Area(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE);

    public boolean isEmpty() {
        return maxX <= minX || maxY <= minY;
    }

    public Area union(Area other) {
        if (other.isEmpty()) return this;
        if (isEmpty()) return other;
        return new Area(Math.min(minX, other.minX), Math.min(minY, other.minY), Math.max(maxX, other.maxX), Math.max(maxY, other.maxY));
    }

    public Area intersect(Area other) {
        return new Area(Math.max(minX, other.minX), Math.max(minY, other.minY), Math.min(maxX, other.maxX), Math.min(maxY, other.maxY));
    }

    public Area scale(float factor) {
        return new Area(minX * factor, minY * factor, maxX * factor, maxY * factor);
    }

    Area expand(float padX, float padY, int width, int height) {
        return new Area(Math.max(0, minX - padX), Math.max(0, minY - padY), Math.min(width, maxX + padX), Math.min(height, maxY + padY));
    }

    boolean contains(Area other) {
        return other.minX >= minX && other.minY >= minY && other.maxX <= maxX && other.maxY <= maxY;
    }

    boolean scissor(RenderPass pass, int screenHeight, int factor, int targetWidth, int targetHeight) {
        int x0 = Math.max(0, (int) Math.floor(minX / factor));
        int x1 = Math.min(targetWidth, (int) Math.ceil(maxX / factor));
        int y0 = Math.max(0, (int) Math.floor((screenHeight - maxY) / factor));
        int y1 = Math.min(targetHeight, (int) Math.ceil((screenHeight - minY) / factor));
        if (x1 <= x0 || y1 <= y0) return false;
        pass.enableScissor(x0, y0, x1 - x0, y1 - y0);
        return true;
    }
}
