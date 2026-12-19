package cn.blockforge.generated.pocketinspect.client;

import java.util.UUID;

import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanCatalog.Group;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.Query;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.Snapshot;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;

final class FloorPlanHud {
    private final FloorPlanMap map = new FloorPlanMap();
    private ClientWorld world;
    private UUID session;
    private Group visible;
    private long revision = -1;
    private int group = -2, ticksUntilQuery;

    void register() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudRenderCallback.EVENT.register(this::render);
    }

    private void tick(MinecraftClient client) {
        if (world != client.world) {
            world = client.world;
            session = UUID.randomUUID();
            visible = null;
            revision = -1;
            group = -2;
            ticksUntilQuery = 0;
        }
        if (world == null || client.player == null || client.currentScreen != null) return;
        if (ticksUntilQuery > 0) { ticksUntilQuery--; return; }
        if (!ClientPlayNetworking.canSend(Query.ID)) return;
        ticksUntilQuery = 5;
        ClientPlayNetworking.send(new Query(session, false, world.getRegistryKey().getValue(), revision, group));
    }

    void receive(Snapshot snapshot) {
        if (world == null || !snapshot.session().equals(session) || !snapshot.dimension().equals(world.getRegistryKey().getValue())) return;
        revision = snapshot.revision();
        group = snapshot.group();
        if (snapshot.catalog() != null) {
            var groups = snapshot.catalog().groups();
            visible = groups.isEmpty() ? null : groups.getFirst();
        }
    }

    private void render(DrawContext g, RenderTickCounter counter) {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (player == null || client.currentScreen != null || client.options.hudHidden) return;
        int width = g.getScaledWindowWidth(), height = g.getScaledWindowHeight();
        var font = client.textRenderer;
        Text prompt = FloorPlanSelection.prompt(client);
        if (prompt != null) {
            String label = font.trimToWidth(prompt.getString(), Math.max(0, width - 24));
            int half = (font.getWidth(label) + 1) / 2 + 6;
            int y = Math.max(8, height - 93);
            g.fill(width / 2 - half, y - 3, width / 2 + half, y + 12, 0xe6101e2b);
            g.drawCenteredTextWithShadow(font, label, width / 2, y, 0xffe9f2f8);
        }
        if (world != client.world || visible == null || visible.plan().at(player.getX(), player.getY(), player.getZ()) < 0) return;
        float delta = counter.getTickDelta(false);
        var pos = player.getLerpedPos(delta);
        int top = player.getStatusEffects().isEmpty() ? 8 : 62;
        int size = Math.min(54, Math.min(width / 3, height - top - 36));
        if (size < 40) return;
        int right = width - 8, left = right - size, bottom = top + size;
        map.viewport(left, top, right, bottom);
        map.drawMinimap(g, font, visible.plan().areas(), pos.x, pos.z, player.getYaw(delta));
        var block = player.getBlockPos();
        String coords = block.getX() + ", " + block.getY() + ", " + block.getZ();
        int center = (left + right) / 2;
        String groupName = visible.name();
        int nameWidth = 2 * Math.min(center - 4, width - 4 - center) - 8;
        if (font.getWidth(groupName) > nameWidth) groupName = font.trimToWidth(groupName, nameWidth - font.getWidth("…")) + "…";
        drawCaption(g, font, groupName, center, bottom + 3, 0xff81c9ed);
        int coordsHalf = (font.getWidth(coords) + 1) / 2 + 4;
        int coordsCenter = Math.min(center, right + 3 - coordsHalf);
        if (coordsCenter - coordsHalf >= 4) drawCaption(g, font, coords, coordsCenter, bottom + 16, 0xffe9f2f8);
    }

    private static void drawCaption(DrawContext g, TextRenderer font, String label, int center, int y, int color) {
        int half = (font.getWidth(label) + 1) / 2;
        g.fill(center - half - 4, y, center + half + 4, y + 12, 0xe6121418);
        g.drawCenteredTextWithShadow(font, label, center, y + 2, color);
    }
}
