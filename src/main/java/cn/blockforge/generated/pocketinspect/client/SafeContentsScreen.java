package cn.blockforge.generated.pocketinspect.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;

final class SafeContentsScreen extends GenericContainerScreen {
    SafeContentsScreen(GenericContainerScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        drawBackground(context, delta, mouseX, mouseY);
    }

    @Override protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        DetectiveTheme.panel(context, x, y, backgroundWidth, backgroundHeight);
        DetectiveTheme.slots(context, handler, x, y);
    }

    @Override protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        context.drawTextWithShadow(textRenderer, title, titleX, titleY, DetectiveTheme.INK);
        context.drawTextWithShadow(textRenderer, playerInventoryTitle, playerInventoryTitleX, playerInventoryTitleY, DetectiveTheme.INK);
    }
}
