package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.DimdMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

final class DetectiveTheme {
    static final int INK = 0xFFFFF0DC;
    static final int MUTED = 0xFFE0BEA0;
    static final int ACCENT = 0xFFFFCB88;
    static final int EDGE = 0xFF896449;
    static final int WELL = 0xDF190F0D;

    private static final Identifier BOARD = texture("case_board");
    private static final Identifier BUTTONS = texture("case_buttons");
    private static final Identifier ICONS = texture("case_icons");
    private static final int BOARD_WIDTH = 1280;
    private static final int BOARD_HEIGHT = 720;

    private DetectiveTheme() {}

    private static Identifier texture(String name) {
        return Identifier.of(DimdMod.MOD_ID, "textures/gui/" + name + ".png");
    }

    static void panel(DrawContext context, int x, int y, int w, int h) {
        if (w < 2 || h < 2) return;
        context.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0xAA080403);
        region(context, BOARD, x, y, w, h, 0, 0, BOARD_WIDTH, BOARD_HEIGHT, BOARD_WIDTH, BOARD_HEIGHT);
        context.fill(x, y, x + w, y + h, 0x76120B09);
        context.drawBorder(x, y, w, h, EDGE);
    }

    static void well(DrawContext context, int x, int y, int w, int h) {
        if (w < 2 || h < 2) return;
        context.fill(x, y, x + w, y + h, WELL);
        context.drawBorder(x, y, w, h, 0xFF654A39);
    }

    static void slot(DrawContext context, int x, int y) {
        context.fill(x, y, x + 18, y + 18, 0xFF34251F);
        context.fill(x + 1, y + 1, x + 17, y + 17, 0xFF514039);
        context.fill(x + 1, y + 17, x + 18, y + 18, 0xFF9A775D);
        context.fill(x + 17, y + 1, x + 18, y + 17, 0xFF9A775D);
    }

    static void slots(DrawContext context, ScreenHandler handler, int x, int y) {
        for (var slot : handler.slots) {
            if (slot.isEnabled()) slot(context, x + slot.x - 1, y + slot.y - 1);
        }
    }

    static void buttonFace(DrawContext context, int x, int y, int w, int h, boolean active, boolean highlighted) {
        int row = state(active, highlighted) * 80;
        // Keep the lens and detective silhouette from stretching on very wide buttons.
        int cap = Math.min(w / 3, Math.max(5, h * 11 / 10));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        region(context, BUTTONS, x, y, cap, h, 0, row, 102, 80, 272, 240);
        region(context, BUTTONS, x + cap, y, w - 2 * cap, h, 102, row, 67, 80, 272, 240);
        region(context, BUTTONS, x + w - cap, y, cap, h, 169, row, 103, 80, 272, 240);
        RenderSystem.disableBlend();
    }

    static void iconButton(DrawContext context, int x, int y, int w, int h, boolean active, boolean highlighted) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        region(context, ICONS, x, y, w, h, 0, state(active, highlighted) * 64, 64, 64, 64, 192);
        RenderSystem.disableBlend();
    }

    static void label(DrawContext context, TextRenderer font, Text text, int x, int y, int w, int h,
                      boolean active, boolean highlighted) {
        context.enableScissor(x + 2, y, x + w - 2, y + h);
        context.drawCenteredTextWithShadow(font, text, x + w / 2, y + (h - 8) / 2,
            !active ? 0xFFB7AAA0 : highlighted ? ACCENT : INK);
        context.disableScissor();
    }

    private static int state(boolean active, boolean highlighted) {
        return !active ? 2 : highlighted ? 1 : 0;
    }

    private static void region(DrawContext context, Identifier id, int x, int y, int w, int h,
                               int u, int v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        if (w > 0 && h > 0) {
            context.drawTexture(id, x, y, w, h, (float) u, (float) v, regionWidth, regionHeight, textureWidth, textureHeight);
        }
    }
}
