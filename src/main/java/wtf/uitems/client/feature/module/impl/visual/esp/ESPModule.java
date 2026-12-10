package wtf.uitems.client.feature.module.impl.visual.esp;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Frustum;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec2f;
import org.joml.Vector4d;
import wtf.uitems.client.feature.helper.impl.LocalDataWatch;
import wtf.uitems.client.feature.helper.impl.player.slot.SlotHelper;
import wtf.uitems.client.feature.helper.impl.render.FrustumHelper;
import wtf.uitems.client.feature.helper.impl.target.TargetList;
import wtf.uitems.client.feature.helper.impl.target.TargetProperty;
import wtf.uitems.client.feature.helper.impl.target.impl.TargetLivingEntity;
import wtf.uitems.client.feature.module.Module;
import wtf.uitems.client.feature.module.ModuleCategory;
import wtf.uitems.client.feature.module.property.impl.bool.MultipleBooleanProperty;
import wtf.uitems.client.renderer.MinecraftRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.ImGuiManager;
import wtf.uitems.client.socket.ClientSocket;
import wtf.uitems.event.impl.render.RenderScreenEvent;
import wtf.uitems.event.subscriber.Subscribe;
import wtf.uitems.utility.player.BlockUtility;
import wtf.uitems.utility.player.PlayerUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.ESPUtility;
import wtf.uitems.utility.socket.user.User;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.UUID;

import static wtf.uitems.client.Constants.mc;

public final class ESPModule extends Module {

    private final ESPSettings settings = new ESPSettings(this);

    private static final Font NAMETAG_FONT = Font.MIFONT;
    private static final Font ICON_FONT = Font.MATERIAL_ICONS;
    private static final DecimalFormat HEALTH_DF = new DecimalFormat("0.#");
    private static final float NAMETAG_FONT_SIZE = 5;
    private static final long DISPLAY_NAME_CACHE_MS = 1000L;

    private final Map<UUID, CachedDisplayName> displayNameCache = new HashMap<>();

    public ESPModule() {
        super("ESP", "Extra sensory perception.", ModuleCategory.VISUAL);
    }

    @Subscribe
    public void onRenderScreen(final RenderScreenEvent event) {
        final ImDrawList draw = ImGuiManager.under();
        if (draw == null) {
            return;
        }
        final long glow = Effects.beginBloom(draw);
        this.render(draw, event.drawContext(), event.tickDelta());
        if (settings.getBloom()) {
            Effects.endBloom(draw, glow);
        }
    }

    private void render(final ImDrawList draw, final DrawContext drawContext, final float tickDelta) {
        final Frustum frustum = FrustumHelper.get();

        if(frustum == null) {
            return;
        }

        final TargetList targetList = LocalDataWatch.getTargetList();
        if (targetList == null || mc.player == null) {
            return;
        }

        final TargetProperty targetProperty = settings.getTargetProperty();

        final List<TargetLivingEntity> targets = targetList.collectTargets(targetProperty.getTargetFlags(), TargetLivingEntity.class);
        if (targets.isEmpty()) {
            return;
        }
        for (final TargetLivingEntity target : targets) {
            if (target.isLocal() && (!targetProperty.isLocalPlayer() || mc.options.getPerspective().isFirstPerson())) {
                continue;
            }

            final LivingEntity entity = target.getEntity();

            if (frustum.isVisible(entity.getBoundingBox())) {
                renderBoxIn2D(draw, drawContext, entity, tickDelta);
            }
        }
    }

    private void renderBoxIn2D(final ImDrawList draw, final DrawContext drawContext, final LivingEntity entity, final float tickDelta) {
        final Vector4d projection = ESPUtility.getEntityPositionsOn2D(entity, tickDelta);

        final float x = (float) projection.x;
        final float y = (float) projection.y;
        final float w = (float) projection.z;
        final float h = (float) projection.w;

        final float thickness = 0.5F;

        if (settings.getBox()) {
            renderFullBox(draw, x, y, w, h, thickness, ColorUtility.applyOpacity(entity.getTeamColorValue(), 1F));
        }

        if (settings.getHealthBar()) {
            renderHealthBar(draw, x, y, h, thickness, entity.getHealth() / entity.getMaxHealth());
        }

        if (settings.areNameTagsEnabled()) {
            renderNameTag(draw, drawContext, entity, x, y, w);
        }
    }

    private void renderHealthBar(final ImDrawList draw, final float x, final float y, final float h, final float thickness, final float healthValue) {
        final float barY = y + (h - (h * healthValue));
        final float barH = h * healthValue;
        if (settings.getHealthBarStroke()) {
            final float barX = x - (thickness * 2) - 0.5F - (settings.getBox() && settings.getBoxStroke() ? 0.5F : 0);
            Draw.rect(draw, barX - thickness, barY - thickness, thickness * 3, barH + thickness * 2, 0xff000000);
            Draw.rect(draw, barX, barY, thickness, barH, 0xff00ff00);
        } else {
            final float barX = x - thickness - 0.5F - (settings.getBox() && settings.getBoxStroke() ? 0.5F : 0);
            Draw.rect(draw, barX, barY, thickness, barH, 0xff00ff00);
        }
    }

    private void renderFullBox(final ImDrawList draw, final float x, final float y, final float w, final float h, final float thickness, final int color) {
        if (settings.getBoxStroke()) {
            final float stroke = thickness * 3;
            Draw.frame(draw, x - thickness, y - thickness, w + thickness * 2, h + thickness * 2, stroke, 0xff000000);
        }
        Draw.frame(draw, x, y, w, h, thickness, color);
    }

    private void renderNameTag(final ImDrawList draw, final DrawContext drawContext, final LivingEntity entity, final float x, final float y, final float w) {
        final MultipleBooleanProperty indicators = settings.getNameTagIndicators();
        final MultipleBooleanProperty elements = settings.getNameTagElements();

        final List<NameTagElement> elementList = new ArrayList<>();

        if (indicators.getProperty("Strength").getValue() && LocalDataWatch.get().getStrengthedPlayerList().contains(entity.getName().getString())) {
            elementList.add(new NameTagElement(new NameTagIcon("\uefe4", 0.25F), 0xFFFF0000));
        }

        if (indicators.getProperty("Sneaking").getValue() && entity.isInSneakingPose()) {
            elementList.add(new NameTagElement(new NameTagIcon("\uf19f"), 0xFFFF5555));
        }

        if (indicators.getProperty("Invisible").getValue() && entity.isInvisible()) {
            elementList.add(new NameTagElement(new NameTagIcon("\ue8f5", 0.3F), 0xFFAAAAAA));
        }

        if (indicators.getProperty("Blocking").getValue() && entity instanceof PlayerEntity player && (BlockUtility.isBlockUseState(player) || BlockUtility.isForceBlockUseState(player) || (player == mc.player && BlockUtility.isNoSlowBlockingState()))) {
            elementList.add(new NameTagElement(new NameTagIcon("\ue1d5", 0.15F), 0xFF41AF7D));
        }

        if (elements.getProperty("Distance").getValue() && entity != mc.player) {
            final NameTagIcon distanceIcon = new NameTagIcon("\ue55c", NameTagIconPosition.RIGHT);
            elementList.add(new NameTagElement(distanceIcon, String.valueOf((int) Math.floor(entity.distanceTo(mc.player))), 0xFFAAAAAA));
        }

        if (elements.getProperty("Name").getValue()) {
            int color = -1;
            String name = Formatting.WHITE + PlayerUtility.getFormattedEntityName(entity);

            final String displayName = resolveDisplayName(entity);

            if (displayName != null) {
                String plain = name.replaceAll("§.", "");
                String suffix = " (" + displayName + ")";
                if (!plain.contains(suffix)) {
                    name += " " + Formatting.GRAY + "(" + Formatting.RESET + displayName + Formatting.GRAY + ")";
                }
                
                // If it's a verified user, use the client theme color
                color = ColorUtility.getClientTheme().first;
            }

            elementList.add(new NameTagElement(name, color));
        }

        if (elements.getProperty("Health").getValue()) {
            final NameTagIcon redHeartIcon = new NameTagIcon(Formatting.RED + "\uE87D", NameTagIconPosition.RIGHT);
            elementList.add(new NameTagElement(redHeartIcon, HEALTH_DF.format(resolveDisplayedHealth(entity)), -1));
            if (entity.getAbsorptionAmount() > 0) {
                final NameTagIcon normalHeartIcon = new NameTagIcon("\uE87D", NameTagIconPosition.RIGHT);
                elementList.add(new NameTagElement(normalHeartIcon, HEALTH_DF.format(entity.getAbsorptionAmount()), 0xFFFFC247));
            }
        }

        renderNameTagElements(draw, elementList, calculateStartingPosition(elementList, x, y, w));

        if (elements.getProperty("Equipment").getValue()) {
            renderEquipment(drawContext, entity, x, y, w, !elementList.isEmpty());
        }
    }

    private void renderEquipment(final DrawContext drawContext, final LivingEntity entity, final float x, final float y, final float w, final boolean hasNametagElements) {
        final List<ItemStack> equipment = new ArrayList<>();

        for (final EquipmentSlot equipmentSlot : AttributeModifierSlot.ARMOR) {
            if (equipmentSlot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
                continue;
            }
            final ItemStack stack = entity.getEquippedStack(equipmentSlot);
            if (stack.isEmpty()) {
                continue;
            }
            equipment.add(stack);
        }

        final ItemStack mainHandStack = entity == mc.player && BlockUtility.isNoSlowBlockingState()
                ? SlotHelper.getInstance().getMainHandStack(mc.player)
                : entity.getMainHandStack();

        if (!mainHandStack.isEmpty()) {
            equipment.add(mainHandStack);
        }

        final float scale = 0.65F;
        final float stackTextScale = 0.6F;

        MinecraftRenderer.addToQueue(() -> {
            for (int i = 0; i < equipment.size(); i++) {
                final ItemStack stack = equipment.get(i);
                final float stackX = x + w / 2 - (equipment.size() * scale * 8) + ((equipment.size() - i - 1) * scale * 16);

                drawContext.getMatrices().pushMatrix();
                drawContext.getMatrices().translate(stackX, y - (hasNametagElements ? 23.5F : 14));
                drawContext.getMatrices().scale(scale, scale);

                drawContext.getMatrices().scale(stackTextScale, stackTextScale);
                drawContext.getMatrices().translate(6, 12);

                drawContext.getMatrices().pushMatrix();

                drawContext.getMatrices().translate(-6, -12);
                drawContext.getMatrices().scale(1 / stackTextScale, 1 / stackTextScale);

                drawContext.drawItem(stack, 0, 0);
                drawContext.getMatrices().popMatrix();

                final AtomicInteger enchantmentCount = new AtomicInteger();
                EnchantmentHelper
                        .getEnchantments(stack)
                        .getEnchantmentEntries()
                        .forEach((entry) -> entry.getKey().getKey().ifPresent(key -> {
                            final String shortName = ESPUtility.ENCHANTMENT_NAMES.get(key);
                            if (shortName == null) {
                                return;
                            }
                            drawContext.drawText(
                                    mc.textRenderer,
                                    Text.of(shortName + entry.getIntValue()).asOrderedText(), 2, 7 + (-8 * enchantmentCount.getAndIncrement()), -1,  true);
                        }));
                drawContext.getMatrices().popMatrix();
            }
        });
    }

    private Vec2f calculateStartingPosition(final List<NameTagElement> elements, final float x, final float y, final float w) {
        float totalWidth = 0;

        for (int i = 0; i < elements.size(); i++) {
            final NameTagElement element = elements.get(i);

            if (element.text() != null) {
                totalWidth += wtf.uitems.client.renderer.imgui.Text.width(NAMETAG_FONT, element.text(), NAMETAG_FONT_SIZE);
            }

            if (element.icon() != null) {
                totalWidth += wtf.uitems.client.renderer.imgui.Text.width(ICON_FONT, element.icon().unicode(), NAMETAG_FONT_SIZE);
            }

            if (i < elements.size() - 1) {
                totalWidth += 5;
            }
        }

        final float middleX = x + w / 2;
        final float startX = middleX - totalWidth / 2;

        return new Vec2f(startX, y - 4.5F);
    }

    private void renderNameTagElements(final ImDrawList draw, final List<NameTagElement> elements, final Vec2f position) {
        float currentX = position.x;

        for (final NameTagElement element : elements) {
            final boolean hasText = element.text() != null;
            final boolean hasIcon = element.icon() != null;

            final float elementWidth = hasText ? wtf.uitems.client.renderer.imgui.Text.width(NAMETAG_FONT, element.text(), NAMETAG_FONT_SIZE) : 0;
            final NameTagIcon icon = element.icon();

            final float iconWidth = hasIcon
                    ? wtf.uitems.client.renderer.imgui.Text.width(ICON_FONT, icon.unicode(), NAMETAG_FONT_SIZE)
                    : 0;

            final float bgPadding = 2;
            final float bgRadius = 2;
            final float bgX = currentX - bgPadding;
            final float bgY = position.y - bgPadding - 4.5F;
            final float bgW = elementWidth + iconWidth + bgPadding * 2;
            final float bgH = NAMETAG_FONT_SIZE + bgPadding * 2;

            Effects.blur(draw, bgX, bgY, bgX + bgW, bgY + bgH, bgRadius);
            Draw.rounded(draw, bgX, bgY, bgW, bgH, bgRadius, ColorUtility.applyOpacity(0xff000000, 0.5F));

            float textX = currentX;

            if (hasIcon && icon.position() == NameTagIconPosition.LEFT) {
                wtf.uitems.client.renderer.imgui.Text.draw(draw, ICON_FONT, icon.unicode(), currentX + icon.horizontalOffset(), position.y + 1, NAMETAG_FONT_SIZE, element.color());
                textX += iconWidth;
            }

            if (hasText) {
                wtf.uitems.client.renderer.imgui.Text.draw(draw, NAMETAG_FONT, element.text(), textX, position.y, NAMETAG_FONT_SIZE, element.color());
            }

            if (hasIcon && icon.position() == NameTagIconPosition.RIGHT) {
                wtf.uitems.client.renderer.imgui.Text.draw(draw, ICON_FONT, icon.unicode(), textX + elementWidth + icon.horizontalOffset(), position.y + 1, NAMETAG_FONT_SIZE, element.color());
            }

            currentX += elementWidth + iconWidth + 5;
        }
    }

    public ESPSettings getSettings() {
        return settings;
    }

    @Override
    protected void onDisable() {
        this.displayNameCache.clear();
        super.onDisable();
    }

    private String resolveDisplayName(final LivingEntity entity) {
        final UUID uuid = entity.getUuid();
        final long now = System.currentTimeMillis();

        final CachedDisplayName cached = this.displayNameCache.get(uuid);
        if (cached != null && cached.expiresAt() > now) {
            return cached.displayName();
        }

        final String entityName = entity instanceof PlayerEntity player
                ? player.getGameProfile().name()
                : entity.getName().getString();

        String displayName = null;

        final wtf.uitems.client.verify.VerifyManager verifyManager = wtf.uitems.client.verify.VerifyManager.getInstance();
        if (verifyManager != null && verifyManager.getTransport() != null) {
            displayName = verifyManager.getTransport().getName(entityName);
        }

        if (displayName == null) {
            final User user = ClientSocket.getInstance().getUserOrNull(uuid);
            if (user != null) {
                displayName = user.getName();
            }
        }

        final UUID sessionUuid = mc.getSession().getUuidOrNull();
        if (sessionUuid != null && uuid.equals(sessionUuid)) {
            final wtf.uitems.client.verify.VerifyManager verifyManagerForSelf = wtf.uitems.client.verify.VerifyManager.getInstance();
            if (verifyManagerForSelf != null) {
                final String verifyName = verifyManagerForSelf.getUsername();
                if (verifyName != null && !verifyName.isEmpty()) {
                    displayName = verifyName;
                }
            }
        }

        this.displayNameCache.put(uuid, new CachedDisplayName(displayName, now + DISPLAY_NAME_CACHE_MS));
        return displayName;
    }

    private float resolveDisplayedHealth(final LivingEntity entity) {
        final String name = entity.getName().getString();
        if (LocalDataWatch.SCOREBOARD_HEALTHS.containsKey(name)) {
            return LocalDataWatch.SCOREBOARD_HEALTHS.get(name).floatValue();
        }

        final String displayName = entity.getDisplayName().getString();
        if (displayName.contains("HP:")) {
            try {
                final String healthStr = displayName.split("HP:")[1].split("]")[0].trim();
                return Float.parseFloat(healthStr);
            } catch (Exception ignored) {
            }
        }

        return entity.getHealth();
    }

    private record CachedDisplayName(String displayName, long expiresAt) {
    }

}
