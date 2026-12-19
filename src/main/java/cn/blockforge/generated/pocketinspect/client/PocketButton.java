package cn.blockforge.generated.pocketinspect.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.narration.NarrationPart;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

public class PocketButton extends ClickableWidget {
    private static final int ICON_SIZE = 16;

    public PocketButton() {
        super(0, 0, ICON_SIZE, ICON_SIZE, Text.translatable("gui.pocket_inspect.pockets"));
        this.setTooltip(Tooltip.of(Text.translatable("gui.pocket_inspect.pockets.tooltip")));
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        DetectiveTheme.iconButton(context, getX(), getY(), ICON_SIZE, ICON_SIZE, active, isHovered() || isFocused());
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        this.playDownSound(MinecraftClient.getInstance().getSoundManager());
        MinecraftClient.getInstance().setScreen(new PocketSelectScreen(null, null));
    }

    @Override
    protected MutableText getNarrationMessage() {
        return Text.translatable("gui.pocket_inspect.pockets");
    }

    @Override
    public void appendClickableNarrations(NarrationMessageBuilder builder) {
        builder.put(NarrationPart.TITLE, this.getNarrationMessage());
    }
}
