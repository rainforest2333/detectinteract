package cn.blockforge.generated.pocketinspect.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

class DetectiveButton extends ButtonWidget {
    DetectiveButton(int x, int y, int width, int height, Text label, PressAction onPress) {
        super(x, y, width, height, label, onPress, DEFAULT_NARRATION_SUPPLIER);
    }

    @Override protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean highlighted = isHovered() || isFocused();
        DetectiveTheme.buttonFace(context, getX(), getY(), getWidth(), getHeight(), active, highlighted);
        drawMessage(context, MinecraftClient.getInstance().textRenderer,
            !active ? 0xFFB7AAA0 : highlighted ? DetectiveTheme.ACCENT : DetectiveTheme.INK);
    }

    static final class Cycle extends DetectiveButton {
        private final java.util.function.IntFunction<Text> label;
        private final java.util.function.IntConsumer changed;
        private final int count;
        private int index;

        Cycle(int x, int y, int width, int height, int count, int initial,
              java.util.function.IntFunction<Text> label, java.util.function.IntConsumer changed) {
            super(x, y, width, height, label.apply(initial), button -> {});
            this.label = label;
            this.changed = changed;
            this.count = count;
            this.index = initial;
        }

        private void cycle(int offset) {
            index = Math.floorMod(index + offset, count);
            setMessage(label.apply(index));
            changed.accept(index);
        }

        @Override public void onPress() {
            cycle(Screen.hasShiftDown() ? -1 : 1);
        }

        @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
            if (!active || !visible || !isMouseOver(mouseX, mouseY) || vertical == 0) return false;
            cycle(vertical > 0 ? -1 : 1);
            return true;
        }
    }
}
