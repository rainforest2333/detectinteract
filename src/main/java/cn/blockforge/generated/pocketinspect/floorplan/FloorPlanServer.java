package cn.blockforge.generated.pocketinspect.floorplan;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class FloorPlanServer {
    private static final Map<UUID, Long> QUERIES = new HashMap<>(), PUBLISHES = new HashMap<>();

    private FloorPlanServer() {}

    public static void register() {
        FloorPlanPackets.register();
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            QUERIES.remove(handler.player.getUuid());
            PUBLISHES.remove(handler.player.getUuid());
        });
        ServerPlayNetworking.registerGlobalReceiver(Query.ID, (p, context) -> query(context.player(), p));
        ServerPlayNetworking.registerGlobalReceiver(Publish.ID, (p, context) -> publish(context.player(), p));
    }

    private static boolean admin(ServerPlayerEntity player) {
        return player.hasPermissionLevel(2) || player.getServer() != null && player.getServer().isHost(player.getGameProfile());
    }

    private static boolean accept(ServerPlayerEntity player, Identifier dimension, Map<UUID, Long> times, long interval) {
        if (!ServerPlayNetworking.canSend(player, Snapshot.ID) || !dimension.equals(player.getWorld().getRegistryKey().getValue())) return false;
        long now = System.nanoTime();
        UUID id = player.getUuid();
        Long last = times.get(id);
        if (last != null && now - last < interval) return false;
        times.put(id, now);
        return true;
    }

    private static void query(ServerPlayerEntity player, Query p) {
        if (!accept(player, p.dimension(), QUERIES, 80_000_000L)) return;
        FloorPlanState state = FloorPlanState.get(player.getServerWorld());
        if (p.edit() && admin(player)) {
            int current = state.catalog.at(player.getX(), player.getY(), player.getZ());
            ServerPlayNetworking.send(player, new Snapshot(p.session(), p.dimension(), state.revision, current, true, false, "", state.catalog));
            return;
        }
        int index = state.catalog.at(player.getX(), player.getY(), player.getZ());
        FloorPlanCatalog visible = p.revision() == state.revision && p.group() == index && !p.edit() ? null
            : state.catalog.view(index);
        ServerPlayNetworking.send(player, new Snapshot(p.session(), p.dimension(), state.revision, index, false, false,
            p.edit() ? "not_admin" : "", visible));
    }

    private static void publish(ServerPlayerEntity player, Publish p) {
        if (!accept(player, p.dimension(), PUBLISHES, 250_000_000L)) return;
        if (!admin(player)) {
            ServerPlayNetworking.send(player, new Snapshot(p.session(), p.dimension(), -1, -1, false, true, "not_admin", null));
            return;
        }
        FloorPlanState state = FloorPlanState.get(player.getServerWorld());
        String error = p.revision() == state.revision ? p.catalog().problem() : "outdated";
        if (error == null) state.publish(p.catalog());
        ServerPlayNetworking.send(player, new Snapshot(p.session(), p.dimension(), state.revision, -1, true, true,
            error == null ? "" : error, error == null ? state.catalog : null));
    }
}
