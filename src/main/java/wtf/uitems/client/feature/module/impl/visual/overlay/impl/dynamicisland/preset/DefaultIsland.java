package wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland.preset;

import com.ibm.icu.impl.Pair;
import imgui.ImDrawList;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import wtf.uitems.client.OpalClient;
import wtf.uitems.client.ReleaseInfo;
import wtf.uitems.client.feature.helper.impl.LocalDataWatch;
import wtf.uitems.client.feature.helper.impl.server.KnownServer;
import wtf.uitems.client.feature.module.impl.visual.overlay.HUDModule;
import wtf.uitems.client.feature.module.impl.visual.overlay.impl.dynamicisland.IslandTrigger;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.render.ClientTheme;
import wtf.uitems.utility.render.ColorUtility;

import static wtf.uitems.client.Constants.mc;

@RequiredArgsConstructor
public class DefaultIsland implements IslandTrigger {
    private final HUDModule module;
    private float width;

    private float calculateWidth() {
        final Font titleFont = Font.PRODUCT_SANS_BOLD;
        final Font footerFont = Font.PRODUCT_SANS_MEDIUM;

        final String opalText = ReleaseInfo.NAME;
        final String releaseType = ReleaseInfo.CHANNEL.toString();
        final String releaseVersion = "ver" + ReleaseInfo.VERSION;

        String serverAddress = "singleplayer";
        String serverPing = "0 ms";

        if (mc.getNetworkHandler() != null) {
            final ServerInfo serverInfo = mc.getNetworkHandler().getServerInfo();
            if (serverInfo != null) {
                final KnownServer currentKnownServer = LocalDataWatch.get().getKnownServerManager().getCurrentServer();

                serverAddress = currentKnownServer != null && currentKnownServer.getProxyServer() != null
                        ? currentKnownServer.getProxyServer().getName().toLowerCase()
                        : module.isDynamicIslandHideServerIP()? "multiplayer"
                        : serverInfo.address.toLowerCase();

                serverAddress = serverAddress.length() > 20
                        ? serverAddress.substring(0, 20 - 3) + "..."
                        : serverAddress;

                long latency = 0;

                final PlayerListEntry playerListEntry = mc.getNetworkHandler().getPlayerListEntry(mc.getSession().getUuidOrNull());
                if (playerListEntry != null) {
                    latency = playerListEntry.getLatency();
                }

                if (latency < 2) {
                    latency = serverInfo.ping;
                }

                serverPing = latency + " ms";
            }
        }

        final float titleTextSize = 11.5f;
        final float secondaryTextSize = 7;
        final float footerTextSize = 6;

        final float releaseInfoWidth = Math.max(
                Text.width(titleFont, releaseType, secondaryTextSize),
                Text.width(footerFont, releaseVersion, footerTextSize)
        );

        return 14 + Text.width(titleFont, opalText, titleTextSize) + releaseInfoWidth + Text.width(titleFont, serverAddress, secondaryTextSize) + 35;
    }

    @Override
    public void renderIsland(ImDrawList draw, DrawContext context, float posX, float posY, float width, float height, float progress) {
        final Font titleFont = Font.PRODUCT_SANS_BOLD;
        final Font footerFont = Font.PRODUCT_SANS_MEDIUM;

        final String opalText = ReleaseInfo.NAME;
        final String releaseType = ReleaseInfo.CHANNEL.toString();
        final String releaseVersion = "ver" + ReleaseInfo.VERSION;

        String serverAddress = "singleplayer";
        String serverPing = "0 ms";

        if (mc.getNetworkHandler() != null) {
            final ServerInfo serverInfo = mc.getNetworkHandler().getServerInfo();
            if (serverInfo != null) {
                final KnownServer currentKnownServer = LocalDataWatch.get().getKnownServerManager().getCurrentServer();

                serverAddress = currentKnownServer != null && currentKnownServer.getProxyServer() != null
                        ? currentKnownServer.getProxyServer().getName().toLowerCase()
                        : module.isDynamicIslandHideServerIP()? "multiplayer"
                        : serverInfo.address.toLowerCase();

                serverAddress = serverAddress.length() > 20
                        ? serverAddress.substring(0, 20 - 3) + "..."
                        : serverAddress;

                long latency = 0;

                final PlayerListEntry playerListEntry = mc.getNetworkHandler().getPlayerListEntry(mc.getSession().getUuidOrNull());
                if (playerListEntry != null) {
                    latency = playerListEntry.getLatency();
                }

                if (latency < 2) {
                    latency = serverInfo.ping;
                }

                serverPing = latency + " ms";
            }
        }

        final float titleTextSize = 11.5f;
        final float secondaryTextSize = 7;
        final float footerTextSize = 6;

        final float releaseInfoWidth = Math.max(
                Text.width(titleFont, releaseType, secondaryTextSize),
                Text.width(footerFont, releaseVersion, footerTextSize)
        );

        final ClientTheme theme = OpalClient.getInstance().getModuleRepository().getModule(HUDModule.class).getThemeMode().getValue();
        final Pair<Integer, Integer> colors = theme.getColors();

        drawUitemsLogo(draw, posX + 6, posY + 6, 16, colors.second, colors.first);

        final float textStart = posX + 24.5f;
        Text.gradient(draw, titleFont, opalText, textStart, posY + 12 + 0.5F + 6, titleTextSize, colors.second, colors.first, false);

        float textXOffset = 3.3f;
        final float releaseTypeStart = textStart + Text.width(titleFont, opalText, titleTextSize) + textXOffset;
        Draw.rect(draw, releaseTypeStart, posY + 8.5f, 0.75F, 12, ColorUtility.MUTED_COLOR);

        Text.draw(draw, titleFont, releaseType, releaseTypeStart + 4, posY + 17.5f / 1.3f, secondaryTextSize, -1);
        Text.draw(draw, footerFont, releaseVersion, releaseTypeStart + 4, posY + 19.5f, footerTextSize, ColorUtility.MUTED_COLOR);

        final float serverIPStart = releaseTypeStart + 4 + releaseInfoWidth + textXOffset;
        Draw.rect(draw, serverIPStart, posY + 8.5f, 0.75F, 12, ColorUtility.MUTED_COLOR);

        Text.draw(draw, titleFont, serverAddress, serverIPStart + 4, posY + 17.5f / 1.3f, secondaryTextSize, -1);
        Text.draw(draw, footerFont, serverPing, serverIPStart + 4, posY + 19.5f, footerTextSize, ColorUtility.MUTED_COLOR);
    }

    private void drawUitemsLogo(ImDrawList draw, float x, float y, float size, int color1, int color2) {
        float padding = size * 0.15f;
        float innerSize = size - padding * 2;
        float strokeWidth = size * 0.12f;

        Draw.gradient(draw, x + padding, y + padding, innerSize, innerSize,
                0, 0, innerSize / 2f, innerSize / 2f, color1, color2, 0);

        float maskWidth = innerSize - strokeWidth * 2;
        Draw.rounded(draw, x + padding + strokeWidth, y + padding, maskWidth, innerSize - strokeWidth,
                0, 0, maskWidth / 2.2f, maskWidth / 2.2f, ColorUtility.applyOpacity(0xFF090909, 150));
    }

    @Override
    public float getIslandWidth() {
        this.width = calculateWidth();
        return this.width;
    }

    @Override
    public float getIslandHeight() {
        return 28;
    }

    @Override
    public int getIslandPriority() {
        return -5;
    }
}
