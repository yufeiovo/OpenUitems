package wtf.uitems.client.feature.module.impl.visual.overlay.impl.targetinfo;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.helper.impl.LocalDataWatch;
import wtf.uitems.client.feature.module.impl.combat.killaura.KillAuraModule;
import wtf.uitems.client.feature.module.impl.combat.killaura.target.CurrentTarget;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.feature.module.property.impl.ScreenPositionProperty;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Colors;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.client.renderer.imgui.Textures;
import wtf.uitems.client.socket.ClientSocket;
import wtf.uitems.utility.misc.chat.ChatUsernameDecorator;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.OrderedTextVisitor;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;
import wtf.uitems.utility.socket.user.User;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static wtf.uitems.client.Constants.mc;

public final class TargetInfoElement implements IOverlayElement {

    private static final Font BOLD_FONT = Font.MIFONT;
    private static final Font MEDIUM_FONT = Font.MIFONT;
    private static final Font ICON_FONT = Font.MATERIAL_ICONS;
    private static final String HEART = "";
    private static final DecimalFormat HEALTH_DF = new DecimalFormat("0.#");

    private final Animation targetAnimation, healthAnimation, cardHealthTextAnimation;
    private final TargetInfoSettings settings;
    private final HUDModule overlay;
    private Target currentTarget, lastTarget;
    private int cardHealthTargetId = -1;

    public TargetInfoElement(final HUDModule module) {
        this.overlay = module;
        this.settings = new TargetInfoSettings(module);

        this.targetAnimation = new Animation(Easing.EASE_OUT_EXPO, 200);
        this.targetAnimation.setValue(1);

        this.healthAnimation = new Animation(Easing.EASE_OUT_EXPO, 1000);
        this.cardHealthTextAnimation = new Animation(Easing.EASE_OUT_EXPO, 350);
    }

    public void initialize() {
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        final Target target = this.getTarget();
        if (target == null) {
            this.cardHealthTargetId = -1;
            return;
        }

        if (this.settings.getMode() == TargetInfoSettings.Mode.CARD) {
            this.renderCardMode(draw, target);
            if (currentTarget != null) {
                lastTarget = currentTarget;
            }
            return;
        }

        final float scale = this.settings.getScale();

        final float targetNameSize = 6;
        final float hpSize = 5;

        String targetName = Formatting.WHITE + target.getFormattedName();
        int targetNameColor = -1;

        String ign = target.entity.getName().getString();
        if (target.entity instanceof net.minecraft.entity.player.PlayerEntity p) {
            ign = p.getGameProfile().name();
        }

        String displayName = null;
        final wtf.uitems.client.verify.VerifyManager verifyManager = wtf.uitems.client.verify.VerifyManager.getInstance();
        if (verifyManager != null && verifyManager.getTransport() != null) {
            displayName = verifyManager.getTransport().getName(ign);
        }
        if (displayName == null) {
            final User user = ClientSocket.getInstance().getUserOrNull(target.entity.getUuid());
            if (user != null) {
                displayName = user.getName();
            }
        }
        if (target.entity.getUuid().equals(mc.getSession().getUuidOrNull())) {
            final String verifyName = wtf.uitems.client.verify.VerifyManager.getInstance().getUsername();
            if (verifyName != null && !verifyName.isEmpty()) {
                displayName = verifyName;
            }
        }

        if (displayName != null) {
            final String plain = targetName.replaceAll("§.", "");
            final String suffix = " (" + displayName + ")";
            if (!plain.contains(suffix)) {
                targetName += " " + Formatting.GRAY + "(" + Formatting.RESET + displayName + Formatting.GRAY + ")";
            }
            targetNameColor = ColorUtility.getClientTheme().first;
        }

        final long skin = skinTexture(target.entity);

        final float padding = 3;
        final float headOffset = 22.5F;
        final float equipmentWidth = 55;

        final ScreenPositionProperty screenPosition = this.settings.getScreenPosition();

        final float width = (padding * 2) + Math.max(50, Math.max(equipmentWidth, Text.width(BOLD_FONT, targetName, targetNameSize))) + headOffset + 1;
        final float height = (padding * 2) + 25.5F;

        final float x = screenPosition.getScaledX();
        final float y = screenPosition.getScaledY();

        screenPosition.setWidth(width * scale);
        screenPosition.setHeight(height * scale);

        final float targetAnimationProgress = this.targetAnimation.getValue();
        final float healthAnimationProgress = this.healthAnimation.getValue();

        final Pair<Integer, Integer> theme = ColorUtility.getClientTheme();

        final float trueHealthPercent = MathHelper.clamp(
                (target.getHealth() + target.entity.getAbsorptionAmount()) / (target.getMaxHealth() + target.entity.getAbsorptionAmount()),
                0, 1
        );

        this.healthAnimation.run(trueHealthPercent);

        final int mark = Draw.mark(draw);
        long glow = Effects.beginBloom(draw);

        overlay.backdrop(draw, x, y, width, height, 4);
        if (this.settings.isGlow()) {
            final long now = System.currentTimeMillis();
            final float t = (float) ((now % 4000L) / 4000.0);
            final float angle = t * 360F;
            final int a1 = (int) (90 + 50 * Math.sin(t * Math.PI * 2));
            final int a2 = (int) (70 + 60 * Math.sin((t + 0.25F) * Math.PI * 2));
            final int c1 = ColorUtility.applyOpacity(theme.first, Math.max(0, Math.min(255, a1)));
            final int c2 = ColorUtility.applyOpacity(theme.second, Math.max(0, Math.min(255, a2)));
            Draw.gradient(draw, x, y, width, height, 4, c1, c2, angle);
            Draw.gradient(draw, x, y, width, height, 4, c2, c1, angle + 110F);
        }
        overlay.tint(draw, x, y, width, height, 4F);

        Text.draw(draw, BOLD_FONT, targetName, x + padding + headOffset, y + 9, targetNameSize, targetNameColor);

        final float absorption = target.entity.getAbsorptionAmount();
        final float heartWidth = Text.width(ICON_FONT, HEART, hpSize);
        final String hp = HEALTH_DF.format(target.getHealth() + absorption);

        Text.draw(draw, ICON_FONT, (absorption > 0 ? "" : Formatting.RED) + HEART, x + width - (padding * 2.5F), y + 29, hpSize, 0xFFFFC247);
        Text.draw(draw, MEDIUM_FONT, hp, x + width - padding - Text.width(MEDIUM_FONT, hp, hpSize) - heartWidth - 0.25F, y + 28.5F, hpSize, -1);

        final float healthBarWidth = width - (padding * 2.75F) - Text.width(MEDIUM_FONT, hp.length() > 2 ? hp : "88.", hpSize) - heartWidth;
        final float barX = x + padding - 0.125F;
        final float barY = y + 24.75F;

        Draw.rounded(draw, barX, barY, healthBarWidth, 4, 5 / 3F,
                ColorUtility.applyOpacity(ColorUtility.darker(theme.second, 0.8F), 0.6F));
        if (healthAnimationProgress > 0.01) {
            Draw.gradient(draw, barX, barY, healthAnimationProgress * healthBarWidth, 4, 5 / 3F,
                    ColorUtility.darker(theme.first, 0.6F), ColorUtility.darker(theme.second, 0.6F), 0);
        }
        if (trueHealthPercent > 0.01) {
            Draw.gradient(draw, barX, barY, trueHealthPercent * healthBarWidth, 4, 5 / 3F, theme.first, theme.second, 0);
            Draw.gradient(draw, barX, barY, trueHealthPercent * healthBarWidth, 4, 5 / 3F,
                    0x00000000, ColorUtility.applyOpacity(0xFF000000, 0.6F), 90);
        }
        Effects.endBloom(draw, glow);

        if (skin != 0) {
            final float headX = x + padding + 0.25F;
            final float headY = y + padding;
            final float headScale = 8 / 3F;
            final float size = 19.5F;
            final float patternX = headX - ((64 - 4.8F) / headScale);
            final float patternY = headY - ((64 - 3) / headScale);
            final float patternSize = 64 * headScale;
            head(draw, skin, headX, headY, size, patternX, patternY, patternSize, 2, hurtTint(target.entity));
        }

        final List<ItemStack> equipment = new ArrayList<>();
        for (final EquipmentSlot equipmentSlot : AttributeModifierSlot.ARMOR) {
            if (equipmentSlot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
                continue;
            }
            equipment.add(target.entity.getEquippedStack(equipmentSlot));
        }
        equipment.add(target.entity.getMainHandStack());
        Collections.reverse(equipment);

        final int equipmentCount = equipment.size();
        glow = Effects.beginBloom(draw);
        for (int i = 0; i < equipmentCount; i++) {
            final float boxX = x + (i * 11.5F) + padding + headOffset - 0.5F;
            final float boxY = y + padding + 8.5F;
            Draw.rounded(draw, boxX, boxY, 10.5F, 10.5F, 1, ColorUtility.applyOpacity(0xFF000000, 0.2F));
        }
        Effects.endBloom(draw, glow);

        Draw.fade(draw, mark, targetAnimationProgress);
        Draw.zoom(draw, mark, x, y, scale);

        final float stackScale = 0.625F * scale;
        final float stackTextScale = 0.6F;
        MinecraftRenderer.addToQueue(() -> {
            context.createNewRootLayer();
            for (int i = 0; i < equipmentCount; i++) {
                final float offsetX = (i * 11.6F) + padding + headOffset - 0.5F / scale;
                final float offsetY = padding + 8.5F;
                final float stackX = x + offsetX * scale;
                final float stackY = y + offsetY * scale;

                context.getMatrices().pushMatrix();
                context.getMatrices().translate(stackX, stackY);
                context.getMatrices().scale(stackScale, stackScale);
                context.getMatrices().scale(stackTextScale, stackTextScale);

                final ItemStack stack = equipment.get(i);
                context.getMatrices().pushMatrix();
                context.getMatrices().transform(new Vector3f(-6, -12, -200));
                context.getMatrices().scale(1 / stackTextScale, 1 / stackTextScale);

                if (!(stack.getItem() instanceof BlockItem) || targetAnimationProgress >= 0.5F) {
                    context.drawItem(stack, 0, 0, -200);
                }
                context.getMatrices().popMatrix();
                context.getMatrices().popMatrix();
            }
        });

        if (currentTarget != null) {
            lastTarget = currentTarget;
        }
    }

    private void renderCardMode(final ImDrawList draw, final Target target) {
        final float scale = this.settings.getScale();
        final float padding = 4F;
        final float radius = 6F;
        final float headSize = 28F;
        final float gap = 6F;

        final String targetName = target.getFormattedName();
        final String ircName = target.entity instanceof net.minecraft.entity.player.PlayerEntity p
                ? ChatUsernameDecorator.getSocketDisplayName(p.getUuid(), p.getGameProfile().name())
                : null;
        final String formattedIrcName = ircName != null && !ircName.isEmpty() ? ircName : null;
        final float nameSize = 10.2F;
        final float hpSize = 6F;
        final float nameWidth = Text.width(BOLD_FONT, targetName, nameSize)
                + (formattedIrcName != null ? Text.width(BOLD_FONT, "(" + formattedIrcName + ")", nameSize - 0.2F) + 2F : 0F);

        final float width = Math.max(120F, padding * 2F + headSize + gap + Math.max(nameWidth, 62F));
        final float height = padding * 2F + headSize;

        final ScreenPositionProperty screenPosition = this.settings.getScreenPosition();
        final float x = screenPosition.getScaledX();
        final float y = screenPosition.getScaledY();
        screenPosition.setWidth(width * scale);
        screenPosition.setHeight(height * scale);

        final Pair<Integer, Integer> theme = ColorUtility.getClientTheme();
        final float realHealth = target.getHealth() + target.entity.getAbsorptionAmount();
        final float totalHealth = Math.max(1F, target.getMaxHealth() + target.entity.getAbsorptionAmount());
        final float trueHealthPercent = MathHelper.clamp(realHealth / totalHealth, 0F, 1F);

        if (this.cardHealthTargetId != target.entity.getId()) {
            this.cardHealthTargetId = target.entity.getId();
            this.cardHealthTextAnimation.setValue(realHealth);
        }
        this.cardHealthTextAnimation.run(realHealth);
        this.healthAnimation.run(trueHealthPercent);

        final float anim = this.targetAnimation.getValue();
        final long now = System.currentTimeMillis();
        final float t = (float) ((now % 3200L) / 3200.0);
        final float angle = t * 360F;

        final long skin = skinTexture(target.entity);

        final int mark = Draw.mark(draw);

        if (Effects.bloom(draw)) {
            final long glow = Effects.beginBloom(draw);
            Draw.outline(draw, x, y, width, height, radius, 1.2F, ColorUtility.applyOpacity(theme.first, 170));
            Draw.outline(draw, x + 0.35F, y + 0.35F, width - 0.7F, height - 0.7F, radius, 1.0F, ColorUtility.applyOpacity(theme.second, 170));
            Effects.endBloomOnly(draw, glow);
        }

        overlay.backdrop(draw, x, y, width, height, radius);
        if (this.settings.isGlow()) {
            final int c1 = ColorUtility.applyOpacity(theme.first, 105);
            final int c2 = ColorUtility.applyOpacity(theme.second, 90);
            Draw.gradient(draw, x, y, width, height, radius, c1, c2, angle);
            Draw.gradient(draw, x, y, width, height, radius, c2, c1, angle + 120F);
        }
        overlay.tint(draw, x, y, width, height, radius);

        final float headX = x + padding;
        final float headY = y + padding;
        if (skin != 0) {
            final float patternSize = headSize * 8F;
            head(draw, skin, headX, headY, headSize, headX - headSize, headY - headSize, patternSize, 4F, hurtTint(target.entity));
            head(draw, skin, headX, headY, headSize, headX - headSize * 5F, headY - headSize, patternSize, 4F, -1);
        }

        final float infoX = headX + headSize + gap;
        final float nameY = y + padding + 10.2F;
        final float hpY = y + padding + 22.8F;
        final float nameEnd = Text.draw(draw, BOLD_FONT, targetName, infoX, nameY, nameSize, -1);

        if (formattedIrcName != null) {
            final int ircColor = ColorUtility.interpolateColorsBackAndForth(16, Math.abs(formattedIrcName.hashCode() % 180), theme.first, theme.second);
            final int grayColor = ColorUtility.applyOpacity(0xFFB0B0B0, 0.88F);
            final float ircSize = nameSize - 0.2F;
            float at = nameEnd + 1.5F;
            at = Text.draw(draw, BOLD_FONT, "(", at, nameY, ircSize, grayColor);
            at = Text.draw(draw, BOLD_FONT, formattedIrcName, at, nameY, ircSize, ircColor);
            Text.draw(draw, BOLD_FONT, ")", at, nameY, ircSize, grayColor);
        }

        final float animatedHpValue = Math.max(0F, this.cardHealthTextAnimation.getValue());
        final String hpText = HEALTH_DF.format(animatedHpValue) + " HP";
        final float hpTextEnd = Text.draw(draw, MEDIUM_FONT, hpText, infoX, hpY, hpSize, ColorUtility.applyOpacity(-1, 0.9F));

        final float barX = hpTextEnd + 4F;
        final float barH = 4.5F;
        final float barY = hpY - 4.9F;
        final float barW = Math.max(22F, x + width - padding - barX);

        Draw.rounded(draw, barX, barY, barW, barH, 2.5F, ColorUtility.applyOpacity(0xFF000000, 0.35F));
        final float easedHealth = MathHelper.clamp(this.healthAnimation.getValue(), 0F, 1F);
        if (easedHealth > 0.001F) {
            final int flowA = ColorUtility.interpolateColorsBackAndForth(16, 0, theme.first, theme.second);
            final int flowB = ColorUtility.interpolateColorsBackAndForth(16, 110, theme.first, theme.second);
            Draw.gradient(draw, barX, barY, barW * easedHealth, barH, 2.5F,
                    ColorUtility.applyOpacity(flowA, 230), ColorUtility.applyOpacity(flowB, 230), 0F);
        }

        Draw.fade(draw, mark, anim);
        Draw.zoom(draw, mark, x, y, scale);
    }

    private static void head(final ImDrawList draw, final long texture, final float x, final float y, final float size,
                             final float patternX, final float patternY, final float patternSize, final float rounding, final int argb) {
        final float u0 = (x - patternX) / patternSize;
        final float v0 = (y - patternY) / patternSize;
        final float u1 = (x + size - patternX) / patternSize;
        final float v1 = (y + size - patternY) / patternSize;
        draw.addImageRounded(texture, x, y, x + size, y + size, u0, v0, u1, v1, Colors.im(argb), rounding, 0);
    }

    private static int hurtTint(final LivingEntity entity) {
        if (entity.hurtTime <= 0 || entity.maxHurtTime <= 0) {
            return -1;
        }
        final float damageFactor = entity.hurtTime / (float) entity.maxHurtTime;
        final float reductionFactor = 0.6F;
        final int gb = Math.round(255 * (1 - damageFactor * reductionFactor));
        return 0xFFFF0000 | gb << 8 | gb;
    }

    @Override
    public boolean isActive() {
        return this.settings.isEnabled();
    }

    private Target getTarget() {
        LivingEntity target = LocalDataWatch.get().lastEntityAttack.getRight();
        if (target != null && !LocalDataWatch.getTargetList().hasTarget(target.getId())) {
            target = null;
        }

        if (target == null) {
            final KillAuraModule killAuraModule = OpalClient.getInstance().getModuleRepository().getModule(KillAuraModule.class);
            if (killAuraModule.isEnabled()) {
                final CurrentTarget killAuraTarget = killAuraModule.getTargeting().getTarget();
                if (killAuraTarget != null) {
                    target = killAuraTarget.getEntity();
                }
            }
        }

        if (target != null) {
            if (this.currentTarget == null || this.currentTarget.entity.getId() != target.getId()) {
                this.currentTarget = new Target(target);
            }
        } else {
            if (mc.currentScreen instanceof ChatScreen) {
                if (this.currentTarget == null || this.currentTarget.entity.getId() != mc.player.getId()) {
                    this.currentTarget = new Target(mc.player);
                }
            } else {
                this.currentTarget = null;
            }
        }

        Target activeTarget = this.currentTarget;
        if (activeTarget == null) {
            if (this.targetAnimation.isFinished()) {
                this.lastTarget = null;
            } else {
                activeTarget = this.lastTarget;
                this.targetAnimation.run(0);
            }
        } else {
            this.targetAnimation.setValue(1);
            this.targetAnimation.reset();
        }

        if (activeTarget != null) {
            activeTarget.updateFormattedName();
        }

        if (this.currentTarget == null && this.lastTarget != null && this.targetAnimation.getValue() == 0) {
            this.lastTarget = null;
        }

        return activeTarget;
    }

    private static long skinTexture(final LivingEntity entity) {
        final Identifier identifier = switch (entity) {
            case AbstractClientPlayerEntity player -> player.getSkin().body().texturePath();
            case SkeletonEntity ignored -> Identifier.ofVanilla("textures/entity/skeleton/skeleton.png");
            case ZombieEntity ignored -> Identifier.ofVanilla("textures/entity/zombie/zombie.png");
            case CreeperEntity ignored -> Identifier.ofVanilla("textures/entity/creeper/creeper.png");
            case PiglinEntity ignored -> Identifier.ofVanilla("textures/entity/piglin/piglin.png");
            default -> null;
        };
        return identifier == null ? 0 : Textures.of(identifier);
    }

    private static final class Target {

        private final LivingEntity entity;
        private String formattedName;

        private Target(final LivingEntity entity) {
            this.entity = entity;
        }

        private float getHealth() {
            final String name = this.entity.getName().getString();
            if (LocalDataWatch.SCOREBOARD_HEALTHS.containsKey(name)) {
                return LocalDataWatch.SCOREBOARD_HEALTHS.get(name).floatValue();
            }

            final String displayName = this.entity.getDisplayName().getString();
            if (displayName.contains("HP:")) {
                try {
                    final String healthStr = displayName.split("HP:")[1].split("]")[0].trim();
                    return Float.parseFloat(healthStr);
                } catch (Exception ignored) {
                }
            }
            return this.entity.getHealth();
        }

        private float getMaxHealth() {
            final String name = this.entity.getName().getString();
            if (LocalDataWatch.SCOREBOARD_HEALTHS.containsKey(name)) {
                return 20.0f;
            }

            final String displayName = this.entity.getDisplayName().getString();
            if (displayName.contains("HP:")) {
                return 20.0f;
            }
            return this.entity.getMaxHealth();
        }

        private String getFormattedName() {
            if (this.formattedName != null) {
                return this.formattedName;
            }
            return this.entity.getName().getString();
        }

        private void updateFormattedName() {
            if (this.entity.getDisplayName() == null) {
                return;
            }
            final OrderedTextVisitor visitor = new OrderedTextVisitor();
            this.entity.getDisplayName().asOrderedText().accept(visitor);
            this.formattedName = visitor.getFormattedString();
        }
    }
}
