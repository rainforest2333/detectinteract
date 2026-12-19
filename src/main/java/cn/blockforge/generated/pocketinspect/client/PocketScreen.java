package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.PocketScreenHandler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

public class PocketScreen extends HandledScreen<PocketScreenHandler> {
    public PocketScreen(PocketScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = 176;
        this.backgroundHeight = 114 + PocketScreenHandler.POCKET_ROWS * 18;
        this.playerInventoryTitleY = this.backgroundHeight - 94;
        this.titleY = 6;
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        drawBackground(context, delta, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        DetectiveTheme.panel(context, x, y, backgroundWidth, backgroundHeight);
        DetectiveTheme.slots(context, handler, x, y);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        context.drawTextWithShadow(textRenderer, title, titleX, titleY, DetectiveTheme.INK);
        context.drawTextWithShadow(textRenderer, playerInventoryTitle, playerInventoryTitleX, playerInventoryTitleY, DetectiveTheme.INK);
        if (!this.handler.canDeposit()) {
            Text hint = Text.translatable("gui.pocket_inspect.take_only");
            context.drawText(
                this.textRenderer,
                hint,
                this.backgroundWidth - 8 - this.textRenderer.getWidth(hint),
                6,
                DetectiveTheme.ACCENT,
                true
            );
        }
    }
}
