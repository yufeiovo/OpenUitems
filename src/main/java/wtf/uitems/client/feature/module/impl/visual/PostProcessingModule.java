package wtf.uitems.client.feature.module.impl.visual;

import wtf.uitems.client.feature.module.Module;
import wtf.uitems.client.feature.module.ModuleCategory;
import wtf.uitems.client.feature.module.property.impl.bool.BooleanProperty;
import wtf.uitems.client.feature.module.property.impl.number.NumberProperty;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.post.PostSettings;
import wtf.uitems.client.screen.click.AbstractClickGui;

import static wtf.uitems.client.Constants.mc;

public final class PostProcessingModule extends Module implements PostSettings {

    private final BooleanProperty blur = new BooleanProperty("Blur", true);
    private final NumberProperty blurRadius = new NumberProperty("Blur radius", 7, 1, 20, 1).hideIf(() -> !blur.getValue());
    private final BooleanProperty bloom = new BooleanProperty("Bloom", true);
    private final NumberProperty bloomRadius = new NumberProperty("Bloom radius", 7, 1, 20, 1).hideIf(() -> !bloom.getValue());

    public PostProcessingModule() {
        super("Post Processing", "Blur and bloom behind the client interface.", ModuleCategory.VISUAL);
        this.setEnabled(true);
        addProperties(blur, blurRadius, bloom, bloomRadius);
        Effects.use(this);
    }

    @Override
    public boolean blur() {
        return isEnabled() && (blur.getValue() || mc.currentScreen instanceof AbstractClickGui);
    }

    @Override
    public int blurRadius() {
        return mc.currentScreen instanceof AbstractClickGui ? 24 : blurRadius.getValue().intValue();
    }

    @Override
    public boolean bloom() {
        return isEnabled() && bloom.getValue() && mc.world != null;
    }

    @Override
    public int bloomRadius() {
        return bloomRadius.getValue().intValue();
    }
}
