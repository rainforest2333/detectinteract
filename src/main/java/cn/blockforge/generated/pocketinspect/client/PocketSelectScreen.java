package cn.blockforge.generated.pocketinspect.client;

import java.util.UUID;

import cn.blockforge.generated.pocketinspect.PocketType;
import cn.blockforge.generated.pocketinspect.SelectPocketPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class PocketSelectScreen extends Screen {
    private static final int CANCEL_HEIGHT = 20;
    private static final int PREVIEW_PADDING = 4;
    private static final int SKIN_HEIGHT = 32;
    private static final int BOTTOM_SPACE = CANCEL_HEIGHT + 14;

    private final UUID owner;
    private int panelWidth;
    private int panelTop;
    private int panelHeight;
    private int previewTop;
    private int skinTop;
    private int skinScale;

    public PocketSelectScreen(UUID owner, String ownerName) {
        super(owner == null
            ? Text.translatable("gui.pocket_inspect.select_self")
            : Text.translatable("gui.pocket_inspect.select_other", ownerName == null ? "" : ownerName));
        this.owner = owner;
    }

    public boolean isSearch() {
        return this.owner != null;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int headerHeight = this.isSearch() ? 36 : 23;
        this.panelWidth = Math.min(this.width - 8, 224);
        this.skinScale = Math.max(1, Math.min(5, Math.min(
            (this.height - 4 - headerHeight - BOTTOM_SPACE - 2 * PREVIEW_PADDING) / SKIN_HEIGHT,
            (this.panelWidth - 24) / 16)));
        this.panelHeight = headerHeight + SKIN_HEIGHT * this.skinScale + 2 * PREVIEW_PADDING + BOTTOM_SPACE;
        this.panelTop = Math.max(2, (this.height - this.panelHeight) / 2);
        this.previewTop = this.panelTop + headerHeight;
        this.skinTop = this.previewTop + PREVIEW_PADDING;

        // Left and right refer to the player, so they are mirrored in a front view.
        this.addPocket(PocketType.LEFT_COAT, 2, 17);
        this.addPocket(PocketType.RIGHT_COAT, -2, 17);
        this.addPocket(PocketType.LEFT_PANTS, 2, 23);
        this.addPocket(PocketType.RIGHT_PANTS, -2, 23);

        int cancelWidth = Math.min(100, this.panelWidth - 16);
        this.addDrawableChild(new DetectiveButton(centerX - cancelWidth / 2,
            this.panelTop + this.panelHeight - CANCEL_HEIGHT - 7, cancelWidth, CANCEL_HEIGHT,
            Text.translatable("gui.pocket_inspect.cancel"), button -> this.close()));
    }

    private void addPocket(PocketType pocket, int x, int y) {
        int size = Math.max(3, 4 * this.skinScale - 1);
        this.addDrawableChild(new PocketMarker(this.width / 2 + x * this.skinScale - size / 2,
            this.skinTop + y * this.skinScale - size / 2, size, pocket.getText(),
            button -> this.choose(pocket.ordinal())));
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        int centerX = this.width / 2;
        int panelLeft = centerX - this.panelWidth / 2;
        DetectiveTheme.panel(context, panelLeft, this.panelTop, this.panelWidth, this.panelHeight);
        int headingY = this.panelTop + 8;
        context.enableScissor(panelLeft + 6, headingY, panelLeft + this.panelWidth - 6, this.previewTop);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, centerX, headingY, DetectiveTheme.INK);
        if (this.isSearch()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                Text.translatable("gui.pocket_inspect.search_hint"), centerX, headingY + 13, DetectiveTheme.MUTED);
        }
        context.disableScissor();

        int previewWidth = Math.max(16 * this.skinScale + 2 * PREVIEW_PADDING, Math.min(112, this.panelWidth - 16));
        DetectiveTheme.well(context, centerX - previewWidth / 2, this.previewTop,
            previewWidth, SKIN_HEIGHT * this.skinScale + 2 * PREVIEW_PADDING);
        this.drawSkin(context);
    }

    private SkinTextures getSkin() {
        if (this.owner == null) {
            return this.client.player == null ? null : this.client.player.getSkinTextures();
        }
        var connection = this.client.getNetworkHandler();
        PlayerListEntry entry = connection == null ? null : connection.getPlayerListEntry(this.owner);
        // Resolve each frame so the real skin replaces the default when the vanilla download finishes.
        return entry == null ? DefaultSkinHelper.getSkinTextures(this.owner) : entry.getSkinTextures();
    }

    private void drawSkin(DrawContext context) {
        SkinTextures skin = this.getSkin();
        if (skin == null) return;
        Identifier texture = skin.texture();
        int armWidth = skin.model() == SkinTextures.Model.SLIM ? 3 : 4;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        this.skinPart(context, texture, -4, 0, 8, 8, 8, 8, 40, 8);
        this.skinPart(context, texture, -4, 8, 8, 12, 20, 20, 20, 36);
        this.skinPart(context, texture, -4 - armWidth, 8, armWidth, 12, 44, 20, 44, 36);
        this.skinPart(context, texture, 4, 8, armWidth, 12, 36, 52, 52, 52);
        this.skinPart(context, texture, -4, 20, 4, 12, 4, 20, 4, 36);
        this.skinPart(context, texture, 0, 20, 4, 12, 20, 52, 4, 52);
        RenderSystem.disableBlend();
    }

    private void skinPart(DrawContext context, Identifier texture, int x, int y, int w, int h,
                          int u, int v, int outerU, int outerV) {
        int left = this.width / 2 + x * this.skinScale;
        int top = this.skinTop + y * this.skinScale;
        context.drawTexture(texture, left, top, w * this.skinScale, h * this.skinScale, u, v, w, h, 64, 64);
        context.drawTexture(texture, left, top, w * this.skinScale, h * this.skinScale, outerU, outerV, w, h, 64, 64);
    }

    private static final class PocketMarker extends ButtonWidget {
        PocketMarker(int x, int y, int size, Text label, PressAction onPress) {
            super(x, y, size, size, label, onPress, DEFAULT_NARRATION_SUPPLIER);
            this.setTooltip(Tooltip.of(label));
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = this.getX(), y = this.getY(), size = this.getWidth();
            boolean highlighted = this.isHovered() || this.isFocused();
            int color = highlighted ? DetectiveTheme.INK : DetectiveTheme.ACCENT;
            context.fill(x, y, x + size, y + size, highlighted ? 0xDB5A3420 : 0xA31F1510);
            context.drawBorder(x, y, size, size, color);
            if (size >= 9) {
                int centerX = x + size / 2;
                int centerY = y + size / 2;
                context.fill(centerX - 2, centerY, centerX + 3, centerY + 1, color);
                context.fill(centerX, centerY - 2, centerX + 1, centerY + 3, color);
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void choose(int index) {
        if (this.client == null || this.client.player == null) {
            return;
        }
        if (!ClientPlayNetworking.canSend(SelectPocketPayload.ID)) {
            this.close();
            return;
        }
        UUID target = this.owner != null ? this.owner : this.client.player.getUuid();
        ClientPlayNetworking.send(new SelectPocketPayload(target, index));
        this.close();
    }
}
