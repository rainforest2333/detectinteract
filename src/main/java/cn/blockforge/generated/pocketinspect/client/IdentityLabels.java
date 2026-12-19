package cn.blockforge.generated.pocketinspect.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.identity.IdentityPackets.Label;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class IdentityLabels {
    private static final Map<UUID, String> ROLES = new HashMap<>();

    private IdentityLabels() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Label.ID, (packet, context) -> ROLES.put(packet.player(), packet.role()));
        ClientPlayConnectionEvents.INIT.register((handler, client) -> ROLES.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ROLES.clear());
    }

    static void clear() {
        ROLES.clear();
    }

    public static String role(UUID player) {
        return ROLES.get(player);
    }
}
