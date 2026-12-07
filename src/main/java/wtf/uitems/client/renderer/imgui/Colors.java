package wtf.uitems.client.renderer.imgui;

public final class Colors {
    private Colors() {
    }

    public static int im(int argb) {
        return (argb & 0xFF00FF00) | (argb >>> 16 & 0xFF) | (argb & 0xFF) << 16;
    }

    public static int im(int argb, float alpha) {
        return Natives.withAlpha(im(argb), Math.round((argb >>> 24) * alpha));
    }
}
