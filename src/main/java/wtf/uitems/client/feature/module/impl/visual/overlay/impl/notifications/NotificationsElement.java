package wtf.uitems.client.feature.module.impl.visual.overlay.impl.notifications;

import imgui.ImDrawList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.IOverlayElement;
import wtf.uitems.client.notification.Notification;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Effects;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.render.animation.Animation;
import wtf.uitems.utility.render.animation.Easing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static wtf.uitems.client.Constants.mc;

public final class NotificationsElement implements IOverlayElement {

    private final Map<Notification, Animation> animations = new HashMap<>();
    private final NotificationSettings settings;
    private final HUDModule overlay;

    public NotificationsElement(final HUDModule module) {
        this.overlay = module;
        this.settings = new NotificationSettings(module);
    }

    public NotificationSettings getSettings() {
        return this.settings;
    }

    @Override
    public void render(final ImDrawList draw, final DrawContext context, final float delta) {
        final List<Notification> notifications = OpalClient.getInstance().getNotificationManager().getNotifications();
        final var theme = ColorUtility.getClientTheme();

        final float padding = 3;
        final float height = 21;
        final float iconSize = 14;
        final float iconOffset = iconSize + padding;

        final Window window = mc.getWindow();
        final float scaledWidth = window.getScaledWidth();
        final float scaledHeight = window.getScaledHeight();

        for (int i = 0; i < notifications.size(); i++) {
            final Notification notification = notifications.get(i);
            final Animation animation = animations.computeIfAbsent(notification, n -> new Animation(Easing.EASE_OUT_EXPO, 400));

            final float width = Math.max(
                    100,
                    iconOffset + Math.max(
                            Text.width(Font.PRODUCT_SANS_BOLD, notification.getTitle(), 7) + (padding * 4),
                            Text.width(Font.PRODUCT_SANS_MEDIUM, notification.getDescription(), 7.5F)
                    )
            );

            final float endX = scaledWidth - width - padding;

            if (!notification.hasExpired()) {
                animation.setStartValue(scaledWidth);
            }
            animation.run(notification.hasExpired() ? scaledWidth : endX);

            final float x = animation.getValue();
            final float y = scaledHeight - (padding * 2) - ((i + 1) * (height + padding));

            final float progress = (float) notification.getTime() / notification.getDuration();
            final int iconColor = notification.getType().getIconColor();

            final long glow = Effects.beginBloom(draw);
            this.overlay.backdrop(draw, x, y, width, height, 4);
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
            this.overlay.tint(draw, x, y, width, height, 4);

            Draw.gradient(draw, x + 0.5F, y + height - 4, (width - 0.5F) * progress, 4, 0, 0, progress > 0.95F ? 4 : 0, 4,
                    0, ColorUtility.applyOpacity(iconColor, 0.25F), 90);

            Draw.rounded(draw, x + padding - 0.5F, y + padding / 2 + 0.5F, iconOffset, iconOffset, 2.75F,
                    ColorUtility.applyOpacity(ColorUtility.darker(iconColor, 0.6F), 0.5F));
            Text.draw(draw, Font.MATERIAL_ICONS, notification.getType().getIcon(), x + padding + 1.25F, y + (padding * 3) + iconOffset / 2, iconSize, iconColor);

            Text.draw(draw, Font.PRODUCT_SANS_BOLD, notification.getTitle(), x + (padding * 2) + iconOffset, y + (padding * 3), 7, -1);
            Text.draw(draw, Font.PRODUCT_SANS_MEDIUM, notification.getDescription(), x + (padding * 2) + iconOffset, y + (padding * 3) + 7.5F, 6.5F, 0xFFAAAAAA);
            Effects.endBloom(draw, glow);

            if (notification.hasExpired() && animation.getValue() == scaledWidth) {
                notifications.remove(notification);
                animations.remove(notification);
            }
        }
    }

    @Override
    public boolean isActive() {
        return !mc.getDebugHud().shouldShowDebugHud() && this.settings.isEnabled();
    }
}
