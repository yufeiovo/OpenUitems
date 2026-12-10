package wtf.uitems.client.screen.auth;

import imgui.ImDrawList;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import wtf.uitems.client.ReleaseInfo;
import wtf.uitems.client.renderer.background.BackgroundRenderer;
import wtf.uitems.client.renderer.imgui.Draw;
import wtf.uitems.client.renderer.imgui.Font;
import wtf.uitems.client.renderer.imgui.ImGuiManager;
import wtf.uitems.client.renderer.imgui.Text;
import wtf.uitems.utility.misc.Multithreading;
import wtf.uitems.utility.misc.math.MathUtility;
import wtf.uitems.utility.render.ColorUtility;
import wtf.uitems.utility.security.SessionUtility;

import java.util.function.Supplier;

import static wtf.uitems.client.Constants.mc;

public final class OpalMicrosoftTokenScreen extends Screen {
    private static final Font TITLE_FONT = Font.PRODUCT_SANS_BOLD;
    private static final Font TEXT_FONT = Font.PRODUCT_SANS_MEDIUM;
    private static final Font SMALL_FONT = Font.PRODUCT_SANS_REGULAR;
    private static final int CENTER_MIDDLE = Text.CENTER | Text.MIDDLE;
    private static final int LEFT_MIDDLE = Text.LEFT | Text.MIDDLE;

    private static final int BG_COLOR = 0xEE111214;
    private static final int FIELD_BG = 0xFF1E1F22;
    private static final int BUTTON_BG = 0xFF222327;

    private final Screen parentScreen;

    private boolean refreshMode;
    private boolean connecting;
    private boolean queuedReturn;
    private int activeField;
    private float animationProgress = 0.0f;
    private long lastTime = System.currentTimeMillis();
    private long successAt;

    private String accessToken = "";
    private String clientId = "";
    private String refreshToken = "";
    private String statusMessage = "Paste a token.";
    private int statusColor = ColorUtility.MUTED_COLOR;

    public OpalMicrosoftTokenScreen(final Screen parentScreen) {
        super(net.minecraft.text.Text.of(ReleaseInfo.NAME + " Microsoft Login"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        this.activeField = 0;
        this.connecting = false;
        this.queuedReturn = false;
        this.successAt = 0L;
        this.animationProgress = 0.0f;
        this.lastTime = System.currentTimeMillis();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // Use our own background pass.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        final long now = System.currentTimeMillis();
        final float dt = (now - lastTime) / 1000.0f;
        lastTime = now;

        animationProgress = MathUtility.interpolate(animationProgress, 1.0f, dt * 4.0f);

        if (queuedReturn && now - successAt > 700L) {
            mc.setScreen(parentScreen);
            return;
        }

        BackgroundRenderer.render(context, mouseX, mouseY, delta);
        final ImDrawList draw = ImGuiManager.under();
        if (draw == null) {
            return;
        }

        final int windowWidth = context.getScaledWindowWidth();
        final int windowHeight = context.getScaledWindowHeight();
        final float panelWidth = 420.0f;
        final float panelHeight = 320.0f;
        final float panelX = (windowWidth - panelWidth) / 2.0f;
        final float panelY = (windowHeight - panelHeight) / 2.0f + (1.0f - animationProgress) * 18.0f;
        final float alpha = animationProgress;

        final com.ibm.icu.impl.Pair<Integer, Integer> themeColors = ColorUtility.getClientTheme();
        final int themeColor = themeColors.first;

        Draw.rounded(draw, panelX - 3.0f, panelY - 3.0f, panelWidth + 6.0f, panelHeight + 6.0f, 14.0f,
                ColorUtility.applyOpacity(0xFF000000, 0.35f * alpha));
        Draw.rounded(draw, panelX, panelY, panelWidth, panelHeight, 12.0f, ColorUtility.applyOpacity(BG_COLOR, alpha));
        Draw.outline(draw, panelX, panelY, panelWidth, panelHeight, 12.0f, 1.0f, ColorUtility.applyOpacity(themeColor, 0.2f * alpha));

        final float centerX = panelX + panelWidth / 2.0f;
        final String title = "Microsoft Token Login";
        final float titleWidth = Text.width(TITLE_FONT, title, 20);
        Text.gradient(draw, TITLE_FONT, title, centerX - titleWidth / 2.0f, panelY + 30.0f, 20.0f,
                ColorUtility.applyOpacity(themeColors.first, alpha), ColorUtility.applyOpacity(themeColors.second, alpha), true);

        Text.draw(draw, SMALL_FONT, "Paste a token to switch the current session.", centerX, panelY + 54.0f, 11.0f,
                ColorUtility.applyOpacity(0xFF9A9A9A, alpha), CENTER_MIDDLE);

        renderModeButton(draw, "Token", !refreshMode, panelX + 24.0f, panelY + 80.0f, 174.0f, 28.0f, mouseX, mouseY, alpha);
        renderModeButton(draw, "Refresh Token", refreshMode, panelX + 222.0f, panelY + 80.0f, 174.0f, 28.0f, mouseX, mouseY, alpha);

        if (!refreshMode) {
            renderInputField(draw, "Token", accessToken, "Paste token", panelX + 24.0f, panelY + 122.0f, panelWidth - 48.0f, 44.0f,
                    activeField == 0, mouseX, mouseY, alpha);
            Text.draw(draw, SMALL_FONT, "Use Ctrl+V to paste. The client id is not required here.", panelX + 24.0f, panelY + 178.0f, 10.0f,
                    ColorUtility.applyOpacity(0xFF8F939A, alpha), LEFT_MIDDLE);
        } else {
            renderInputField(draw, "Client ID (optional)", clientId, "00000000402b5328", panelX + 24.0f, panelY + 122.0f, panelWidth - 48.0f, 44.0f,
                    activeField == 0, mouseX, mouseY, alpha);
            renderInputField(draw, "Refresh Token", refreshToken, "Paste refresh token", panelX + 24.0f, panelY + 176.0f, panelWidth - 48.0f, 44.0f,
                    activeField == 1, mouseX, mouseY, alpha);
            Text.draw(draw, SMALL_FONT, "Leave client id blank to use the default app id.", panelX + 24.0f, panelY + 232.0f, 10.0f,
                    ColorUtility.applyOpacity(0xFF8F939A, alpha), LEFT_MIDDLE);
        }

        renderActionButton(draw, "Login", panelX + 24.0f, panelY + 260.0f, 178.0f, 34.0f, mouseX, mouseY, alpha, connecting);
        renderActionButton(draw, "Back", panelX + 218.0f, panelY + 260.0f, 178.0f, 34.0f, mouseX, mouseY, alpha, false);

        Text.draw(draw, TEXT_FONT, statusMessage, centerX, panelY + 304.0f, 11.0f, ColorUtility.applyOpacity(statusColor, alpha), CENTER_MIDDLE);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        final double mouseX = click.x();
        final double mouseY = click.y();
        final int button = click.button();

        if (button == 0) {
            final float panelWidth = 420.0f;
            final float panelHeight = 320.0f;
            final float panelX = (mc.getWindow().getScaledWidth() - panelWidth) / 2.0f;
            final float panelY = (mc.getWindow().getScaledHeight() - panelHeight) / 2.0f + (1.0f - animationProgress) * 18.0f;

            if (isHovered(mouseX, mouseY, panelX + 24.0f, panelY + 80.0f, 174.0f, 28.0f)) {
                refreshMode = false;
                activeField = 0;
                statusMessage = "Paste a Microsoft access token.";
                statusColor = ColorUtility.MUTED_COLOR;
                return true;
            }

            if (isHovered(mouseX, mouseY, panelX + 222.0f, panelY + 80.0f, 174.0f, 28.0f)) {
                refreshMode = true;
                activeField = 1;
                statusMessage = "Paste your refresh token.";
                statusColor = ColorUtility.MUTED_COLOR;
                return true;
            }

            if (!refreshMode) {
                if (isHovered(mouseX, mouseY, panelX + 24.0f, panelY + 122.0f, panelWidth - 48.0f, 44.0f)) {
                    activeField = 0;
                    return true;
                }
            } else {
                if (isHovered(mouseX, mouseY, panelX + 24.0f, panelY + 122.0f, panelWidth - 48.0f, 44.0f)) {
                    activeField = 0;
                    return true;
                }

                if (isHovered(mouseX, mouseY, panelX + 24.0f, panelY + 176.0f, panelWidth - 48.0f, 44.0f)) {
                    activeField = 1;
                    return true;
                }
            }

            if (isHovered(mouseX, mouseY, panelX + 24.0f, panelY + 260.0f, 178.0f, 34.0f)) {
                handleLogin();
                return true;
            }

            if (isHovered(mouseX, mouseY, panelX + 218.0f, panelY + 260.0f, 178.0f, 34.0f)) {
                goBack();
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        final int keyCode = keyInput.key();
        final int modifiers = keyInput.modifiers();

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            goBack();
            return true;
        }

        if (connecting) {
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_V && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            insertClipboard();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_TAB) {
            cycleField();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            handleLogin();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            deleteFromActiveField();
            return true;
        }

        return true;
    }

    @Override
    public boolean charTyped(CharInput charInput) {
        if (connecting) {
            return true;
        }

        final char chr = (char) charInput.codepoint();
        if (Character.isISOControl(chr)) {
            return true;
        }

        appendToActiveField(chr);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void handleLogin() {
        if (connecting) {
            return;
        }

        final Supplier<SessionUtility.MicrosoftLoginResult> task;
        final String modeText;

        if (!refreshMode) {
            final String token = accessToken.trim();
            if (token.isEmpty()) {
                statusMessage = "Token is empty.";
                statusColor = 0xFFFF5050;
                return;
            }

            modeText = "token";
            statusMessage = "Logging in with token...";
            statusColor = ColorUtility.getClientTheme().first;
            task = () -> SessionUtility.loginWithToken(token);
        } else {
            final String token = refreshToken.trim();
            if (token.isEmpty()) {
                statusMessage = "Refresh token is empty.";
                statusColor = 0xFFFF5050;
                return;
            }

            final String clientIdValue = clientId.trim();
            modeText = "refresh token";
            statusMessage = "Logging in with refresh token...";
            statusColor = ColorUtility.getClientTheme().first;
            task = () -> SessionUtility.loginWithMicrosoftRefreshToken(clientIdValue, token);
        }

        connecting = true;
        final String finalModeText = modeText;
        Multithreading.runAsync(() -> {
            try {
                final SessionUtility.MicrosoftLoginResult result = task.get();
                mc.execute(() -> {
                    connecting = false;
                    if (result.success()) {
                        SessionUtility.applyMinecraftSession(result);
                        statusMessage = result.message();
                        statusColor = 0xFF50FF50;
                        if (mc.currentScreen == this && parentScreen != null) {
                            queuedReturn = true;
                            successAt = System.currentTimeMillis();
                        }
                    } else {
                        statusMessage = finalModeText.substring(0, 1).toUpperCase() + finalModeText.substring(1) + " login failed: " + result.message();
                        statusColor = 0xFFFF5050;
                    }
                });
            } catch (Exception exception) {
                final String message = exception.getMessage() == null || exception.getMessage().isBlank()
                        ? "Unknown error."
                        : exception.getMessage();
                mc.execute(() -> {
                    connecting = false;
                    statusMessage = finalModeText.substring(0, 1).toUpperCase() + finalModeText.substring(1) + " login failed: " + message;
                    statusColor = 0xFFFF5050;
                });
            }
        });
    }

    private void renderModeButton(final ImDrawList draw, final String text, final boolean active, final float x, final float y,
                                  final float width, final float height, final int mouseX, final int mouseY, final float alpha) {
        final int themeColor = ColorUtility.getClientTheme().first;
        final boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);

        Draw.rounded(draw, x, y, width, height, 8.0f, ColorUtility.applyOpacity(active ? themeColor : BUTTON_BG, alpha));
        final float accentAlpha = Math.min(1.0f, hovered ? 0.35f : 0.18f) * alpha;
        Draw.gradient(draw, x, y, width, height, 8.0f,
                ColorUtility.applyOpacity(themeColor, accentAlpha),
                ColorUtility.applyOpacity(ColorUtility.brighter(themeColor, 0.08f), accentAlpha),
                0);
        Draw.outline(draw, x, y, width, height, 8.0f, 1.0f, ColorUtility.applyOpacity(0x15FFFFFF, alpha));

        Text.draw(draw, TEXT_FONT, text, x + width / 2.0f, y + height / 2.0f + 1.0f, 12.5f,
                ColorUtility.applyOpacity(0xFFFFFFFF, alpha), CENTER_MIDDLE);
    }

    private void renderActionButton(final ImDrawList draw, final String text, final float x, final float y, final float width, final float height,
                                    final int mouseX, final int mouseY, final float alpha, final boolean disabled) {
        final int themeColor = ColorUtility.getClientTheme().first;
        final boolean hovered = !disabled && isHovered(mouseX, mouseY, x, y, width, height);
        final int fillColor = disabled ? 0xFF1A1B1E : ColorUtility.interpolateColors(BUTTON_BG, themeColor, hovered ? 0.45f : 0.0f);

        Draw.rounded(draw, x, y, width, height, 8.0f, ColorUtility.applyOpacity(fillColor, alpha));
        Draw.outline(draw, x, y, width, height, 8.0f, 1.0f, ColorUtility.applyOpacity(disabled ? 0x20FFFFFF : 0x15FFFFFF, alpha));

        Text.draw(draw, TEXT_FONT, disabled ? "Logging in..." : text, x + width / 2.0f, y + height / 2.0f + 1.0f, 12.5f,
                ColorUtility.applyOpacity(disabled ? 0xFFB0B0B0 : 0xFFFFFFFF, alpha), CENTER_MIDDLE);
    }

    private void renderInputField(final ImDrawList draw, final String label, final String value, final String placeholder, final float x, final float y,
                                  final float width, final float height, final boolean active, final int mouseX, final int mouseY, final float alpha) {
        final int themeColor = ColorUtility.getClientTheme().first;
        final boolean hovered = isHovered(mouseX, mouseY, x, y, width, height);

        Draw.rounded(draw, x, y, width, height, 8.0f, ColorUtility.applyOpacity(FIELD_BG, alpha));
        Draw.outline(draw, x, y, width, height, 8.0f, 1.0f,
                ColorUtility.applyOpacity(active || hovered ? themeColor : 0xFF353535, 0.55f * alpha));

        Text.draw(draw, TEXT_FONT, label, x + 12.0f, y + 11.0f, 10.0f,
                ColorUtility.applyOpacity(active ? themeColor : 0xFF9A9A9A, alpha), LEFT_MIDDLE);

        final String drawValue = value == null ? "" : value;
        final String drawText = drawValue.isEmpty() && !active ? placeholder : drawValue;
        final int drawColor = drawValue.isEmpty() ? 0xFF70757C : 0xFFFFFFFF;
        final float textSize = drawValue.isEmpty() ? 11.0f : 12.0f;

        final float textWidth = Text.width(TEXT_FONT, drawText, textSize);
        final float availableWidth = width - 24.0f;
        final float offsetX = Math.max(0.0f, textWidth - availableWidth);

        Draw.clip(draw, x + 12.0f, y + 18.0f, availableWidth, height - 22.0f);
        if (!drawText.isEmpty()) {
            Text.draw(draw, TEXT_FONT, drawText, x + 12.0f - offsetX, y + 30.0f, textSize,
                    ColorUtility.applyOpacity(drawColor, alpha), LEFT_MIDDLE);
        }

        if (!connecting && active && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            final float cursorX = x + 12.0f - offsetX + (drawValue.isEmpty() ? 0.0f : textWidth) + 1.0f;
            Draw.rect(draw, cursorX, y + 23.0f, 1.0f, 12.0f, ColorUtility.applyOpacity(themeColor, alpha));
        }
        Draw.unclip(draw);
    }

    private void appendToActiveField(final char chr) {
        if (!refreshMode) {
            accessToken += chr;
            activeField = 0;
            return;
        }

        if (activeField == 0) {
            clientId += chr;
        } else {
            refreshToken += chr;
        }
    }

    private void deleteFromActiveField() {
        if (!refreshMode) {
            if (!accessToken.isEmpty()) {
                accessToken = accessToken.substring(0, accessToken.length() - 1);
            }
            return;
        }

        if (activeField == 0) {
            if (!clientId.isEmpty()) {
                clientId = clientId.substring(0, clientId.length() - 1);
            }
        } else if (!refreshToken.isEmpty()) {
            refreshToken = refreshToken.substring(0, refreshToken.length() - 1);
        }
    }

    private void cycleField() {
        if (!refreshMode) {
            activeField = 0;
            return;
        }

        activeField = (activeField + 1) % 2;
    }

    private void insertClipboard() {
        final String clipboard = mc.keyboard.getClipboard();
        if (clipboard == null || clipboard.isBlank()) {
            return;
        }

        final String cleaned = clipboard.replace("\r", "").replace("\n", "").trim();
        if (cleaned.isEmpty()) {
            return;
        }

        if (!refreshMode) {
            accessToken += cleaned;
            activeField = 0;
            return;
        }

        if (activeField == 0) {
            clientId += cleaned;
        } else {
            refreshToken += cleaned;
        }
    }

    private void goBack() {
        if (parentScreen != null) {
            mc.setScreen(parentScreen);
        } else {
            mc.setScreen(null);
        }
    }

    private boolean isHovered(final double mouseX, final double mouseY, final float x, final float y, final float width, final float height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }
}
