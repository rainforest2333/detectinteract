package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.Query;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.Snapshot;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

final class FloorPlanKeys {
    private FloorPlanKeys() {}

    static void register() {
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.pocket_inspect.floor_plan",
            GLFW.GLFW_KEY_M, KeyBinding.MISC_CATEGORY));
        var hud = new FloorPlanHud();
        hud.register();
        FloorPlanSelection.register();
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.ID, (payload, context) -> {
            hud.receive(payload);
            if (context.client().currentScreen instanceof FloorPlanScreen screen) screen.receive(payload);
        });
        ClientTickEvents.END_CLIENT_TICK.register(new ClientTickEvents.EndTick() {
            private long started;
            private boolean consumed;

            @Override public void onEndTick(net.minecraft.client.MinecraftClient client) {
                boolean tapped = false;
                while (key.wasPressed()) tapped = true;
                if (client.currentScreen != null || client.player == null || !client.isWindowFocused() || FloorPlanSelection.activeIn(client)) {
                    started = 0;
                    if (!key.isPressed()) consumed = false;
                    return;
                }
                if (consumed) {
                    if (!key.isPressed()) consumed = false;
                    return;
                }
                if (key.isPressed()) {
                    if (started == 0 && tapped) started = System.nanoTime();
                    if (started == 0 || System.nanoTime() - started < 550_000_000L) return;
                    consumed = true;
                } else if (started == 0 && !tapped) return;
                boolean edit = consumed;
                started = 0;
                if (ClientPlayNetworking.canSend(Query.ID)) client.setScreen(new FloorPlanScreen(edit));
                else client.player.sendMessage(Text.translatable("gui.pocket_inspect.floor_plan.unavailable"), true);
            }
        });
    }
}
