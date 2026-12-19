package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.ModItemGroups.Category;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class CreativeCategoryButtons extends ButtonWidget {
    public static final int SIDE_WIDTH = 28;
    private static final int TAB_HEIGHT = 26;
    private static final int SPRITE_DEPTH = 32;
    private static final int COMPACT_SIZE = 18;
    private static final Identifier SELECTED = Identifier.ofVanilla("container/creative_inventory/tab_top_selected_1");
    private static final Identifier UNSELECTED = Identifier.ofVanilla("container/creative_inventory/tab_top_unselected_1");

    private final ItemStack icon;
    private final BooleanSupplier selected;
    private final boolean compact;

    public CreativeCategoryButtons(int panelX, int panelY, Category category, Runnable select,
                                   BooleanSupplier selected) {
        super(panelX >= SIDE_WIDTH ? panelX - SIDE_WIDTH : panelX + 99 + 22 * category.ordinal(),
            panelX >= SIDE_WIDTH ? panelY + 11 + (TAB_HEIGHT + 3) * category.ordinal() : panelY + 1,
            panelX >= SIDE_WIDTH ? SIDE_WIDTH : COMPACT_SIZE,
            panelX >= SIDE_WIDTH ? TAB_HEIGHT : COMPACT_SIZE,
            category.displayName(), button -> select.run(), DEFAULT_NARRATION_SUPPLIER);
        this.icon = category.icon();
        this.selected = selected;
        this.compact = panelX < SIDE_WIDTH;
        setTooltip(Tooltip.of(getMessage()));
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean current = selected.getAsBoolean();
        int x = getX();
        int y = getY();
        if (compact) {
            context.fill(x, y, x + COMPACT_SIZE, y + COMPACT_SIZE, current ? 0xFFDCDCDC : 0xFF8B8B8B);
            context.drawBorder(x, y, COMPACT_SIZE, COMPACT_SIZE, current ? 0xFF404040 : 0xFF696969);
            context.drawItem(icon, x + 1, y + 1);
        } else {
            // 旋转原版上方页签。只让选中页签跨过面板边框，形成连续的灰色底面。
            if (!current) context.enableScissor(x, y, getRight(), y + TAB_HEIGHT);
            var matrices = context.getMatrices();
            matrices.push();
            matrices.translate(x + (current ? 0 : 2), y + TAB_HEIGHT, 0);
            matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(90));
            context.drawGuiTexture(current ? SELECTED : UNSELECTED, 0, 0, TAB_HEIGHT, SPRITE_DEPTH);
            matrices.pop();
            if (!current) context.disableScissor();
            context.drawItem(icon, x + 6 + (current ? 0 : 1), y + 5);
        }
        if (isFocused()) {
            context.drawBorder(x + 1, y + 1, getWidth() - 2, getHeight() - 2, 0xFFFFFFFF);
        }
    }
}
