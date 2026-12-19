package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.SelectPocketPayload;
import cn.blockforge.generated.pocketinspect.client.mixin.HandledScreenLayoutAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

public final class InventoryPocketButtons {
    private static final int SIDE_BY_SIDE_MIN_WIDTH = 379;
    private static final int SIDE_GAP = 4;
    private static final int STATUS_EFFECT_MIN_SPACE = 34;
    private static final int CREATIVE_BOTTOM_TAB_HEIGHT = 32;

    private InventoryPocketButtons() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen)
                || client.currentScreen != screen || !ClientPlayNetworking.canSend(SelectPocketPayload.ID)) return;

            var buttons = Screens.getButtons(screen);
            buttons.removeIf(PocketButton.class::isInstance);
            PocketButton button = new PocketButton();
            updateLayout(client, screen, button);
            buttons.add(button);
            ScreenEvents.beforeRender(screen).register((current, context, mouseX, mouseY, delta) ->
                updateLayout(client, current, button));
        });
    }

    private static void updateLayout(MinecraftClient client, Screen screen, PocketButton button) {
        HandledScreenLayoutAccessor panel = (HandledScreenLayoutAccessor) screen;
        int x = panel.pocketInspect$getPanelX();
        int y = panel.pocketInspect$getPanelY();
        int right = x + panel.pocketInspect$getPanelWidth();
        int free = screen.width - right;
        int size = button.getWidth();

        // 状态效果从面板右侧的顶端开始排列，存在时把口袋放在效果列表上方。
        boolean effectsAtRight = free >= STATUS_EFFECT_MIN_SPACE && client.player != null
            && !client.player.getStatusEffects().isEmpty();
        if (effectsAtRight && y >= size + SIDE_GAP) {
            button.setX(right + SIDE_GAP);
            button.setY(y - size - SIDE_GAP);
        } else if (!effectsAtRight && free >= size) {
            button.setX(right + Math.min(SIDE_GAP, free - size));
            button.setY(y + 5);
        } else if (screen instanceof InventoryScreen) {
            button.setX(right - size - SIDE_GAP);
            button.setY(y + 4);
        } else {
            int belowTabs = y + panel.pocketInspect$getPanelHeight() + CREATIVE_BOTTOM_TAB_HEIGHT + SIDE_GAP;
            if (belowTabs + size <= screen.height) {
                button.setX(right - size);
                button.setY(belowTabs);
            } else {
                button.setX(0);
                button.setY(0);
            }
        }

        // 窄窗口展开配方书时，原版会隐藏整个背包面板。
        button.visible = !(screen instanceof InventoryScreen inventory) || screen.width >= SIDE_BY_SIDE_MIN_WIDTH
            || !inventory.getRecipeBookWidget().isOpen();
    }
}
