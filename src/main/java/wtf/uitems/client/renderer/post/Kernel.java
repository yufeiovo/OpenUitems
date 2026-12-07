package wtf.uitems.client.renderer.post;

record Kernel(int factor, float sigma, int radius) {
    static Kernel blur(int radius) {
        return of((float) Math.sqrt(radius * (radius + 1.0)));
    }

    static Kernel glow(int radius) {
        int box = Math.clamp(Math.round(radius * 0.5F), 1, 10);
        return of((float) Math.sqrt(4.0 * box * (box + 1) + 0.75));
    }

    private static Kernel of(float sigma) {
        int factor = sigma < 10 ? 2 : sigma < 20 ? 4 : 8;
        float low = (float) Math.sqrt(Math.max(sigma * sigma - factor * factor * 0.25F, 0.25F)) / factor;
        return new Kernel(factor, low, Math.max(1, (int) Math.ceil(low * 3)));
    }

    float reach() {
        return (radius + 1) * factor;
    }

    int size(int full) {
        return Math.max(1, (full + factor - 1) / factor);
    }

    Regions regions(Area area, int width, int height) {
        Area vertical = area.expand(factor, factor, width, height);
        Area horizontal = vertical.expand(0, reach(), width, height);
        return new Regions(vertical, horizontal, horizontal.expand(reach(), 0, width, height));
    }

    record Regions(Area vertical, Area horizontal, Area source) {
    }
}
