package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.safe.SafePinHandler;
import cn.blockforge.generated.pocketinspect.safe.SafeRegistry;
import cn.blockforge.generated.pocketinspect.safe.SubmitSafePinPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class SafePinScreen extends HandledScreen<SafePinHandler> {
    private final StringBuilder pin = new StringBuilder(SafeRegistry.MAX_PIN_LENGTH);
    private ButtonWidget confirm;

    public SafePinScreen(SafePinHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        backgroundWidth = 176;
        backgroundHeight = 179;
    }

    @Override
    protected void init() {
        super.init();
        for (int digit = 1; digit <= 9; digit++) {
            int value = digit;
            addKey(Text.literal(Integer.toString(digit)), (digit - 1) % 3, (digit - 1) / 3,
                button -> appendDigit((char) ('0' + value)));
        }
        addKey(Text.translatable("gui.pocket_inspect.safe_clear"), 0, 3, button -> {
            pin.setLength(0);
            updateConfirm();
        });
        addKey(Text.literal("0"), 1, 3, button -> appendDigit('0'));
        addKey(Text.translatable("gui.pocket_inspect.safe_delete"), 2, 3, button -> deleteDigit());
        confirm = addDrawableChild(new DetectiveButton(x + 19, y + 149, 138, 20,
            Text.translatable("gui.pocket_inspect.safe_confirm"), button -> submit()));
        updateConfirm();
    }

    private void addKey(Text label, int column, int row, ButtonWidget.PressAction action) {
        addDrawableChild(new DetectiveButton(x + 19 + column * 47, y + 58 + row * 22, 44, 20, label, action));
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        drawBackground(context, delta, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        DetectiveTheme.panel(context, x, y, backgroundWidth, backgroundHeight);
        DetectiveTheme.well(context, x + 19, y + 21, 138, 19);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        context.drawCenteredTextWithShadow(textRenderer, title, backgroundWidth / 2, 8, DetectiveTheme.INK);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("*".repeat(pin.length())), backgroundWidth / 2, 27, 0xFFFFCC72);
        String hint = switch (handler.status()) {
            case SafePinHandler.WRONG_PIN -> "gui.pocket_inspect.safe_wrong_pin";
            case SafePinHandler.RETRY_LATER -> "gui.pocket_inspect.safe_retry_later";
            default -> "gui.pocket_inspect.safe_pin_length";
        };
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable(hint), backgroundWidth / 2, 45,
            handler.status() == 0 ? 0xFFB9C8D9 : 0xFFFFAD99);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (chr >= '0' && chr <= '9') {
            appendDigit(chr);
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            deleteDigit();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        if ((keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9)
            || (keyCode >= GLFW.GLFW_KEY_KP_0 && keyCode <= GLFW.GLFW_KEY_KP_9)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void appendDigit(char digit) {
        if (pin.length() < SafeRegistry.MAX_PIN_LENGTH) {
            pin.append(digit);
            updateConfirm();
        }
    }

    private void deleteDigit() {
        if (!pin.isEmpty()) {
            pin.deleteCharAt(pin.length() - 1);
            updateConfirm();
        }
    }

    private void submit() {
        if (pin.length() >= SafeRegistry.MIN_PIN_LENGTH) {
            ClientPlayNetworking.send(new SubmitSafePinPayload(handler.syncId, pin.toString()));
            pin.setLength(0);
            updateConfirm();
        }
    }

    private void updateConfirm() {
        confirm.active = pin.length() >= SafeRegistry.MIN_PIN_LENGTH;
    }
}
