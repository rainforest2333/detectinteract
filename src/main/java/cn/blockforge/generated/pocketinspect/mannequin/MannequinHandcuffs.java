package cn.blockforge.generated.pocketinspect.mannequin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.identity.IdentityState;
import cn.blockforge.generated.pocketinspect.identity.IdentityState.PendingVote;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.Cuffs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

final class MannequinHandcuffs {
    private static final int DURATION_TICKS = 5 * 20;
    private static final Map<ServerWorld, Map<UUID, Session>> ACTIVE = new HashMap<>();

    private MannequinHandcuffs() {}

    static void register() {
        ServerTickEvents.END_WORLD_TICK.register(MannequinHandcuffs::tick);
        EntityTrackingEvents.STOP_TRACKING.register((entity, player) -> {
            if (entity instanceof MannequinEntity mannequin && entity.getWorld() instanceof ServerWorld world) {
                var sessions = ACTIVE.get(world);
                var session = sessions == null ? null : sessions.get(mannequin.getUuid());
                if (session != null) session.viewers.remove(player);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof MannequinEntity mannequin && mannequin.getRemovalReason() != null
                && mannequin.getRemovalReason().shouldDestroy()) {
                var sessions = ACTIVE.get(world);
                var session = sessions == null ? null : sessions.remove(mannequin.getUuid());
                if (session != null) session.clear(mannequin);
                IdentityState.get(world.getServer()).unbind(mannequin.getUuid());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
    }

    static boolean interact(ServerPlayerEntity player, MannequinEntity mannequin, boolean holdingCuffs) {
        ServerWorld world = player.getServerWorld();
        if (!player.isAlive() || player.isSpectator() || mannequin.isRemoved()
            || mannequin.getWorld() != world || !player.canInteractWithEntity(mannequin, 0.0)) return true;

        var sessions = ACTIVE.get(world);
        UUID mannequinId = mannequin.getUuid();
        var session = sessions == null ? null : sessions.get(mannequinId);
        if (session != null) {
            if (session.owner.equals(player.getUuid())) {
                session.clear(mannequin);
                sessions.remove(mannequinId);
                return true;
            }
            return holdingCuffs;
        }
        if (!holdingCuffs) return false;

        var vote = IdentityState.get(world.getServer()).prepareVote(player.getUuid(), mannequinId);
        session = new Session(player.getUuid(), world.getTime() + DURATION_TICKS, vote);
        ACTIVE.computeIfAbsent(world, key -> new HashMap<>()).put(mannequinId, session);
        session.sync(mannequin);
        return true;
    }

    static boolean isActive(ServerWorld world, MannequinEntity mannequin) {
        var sessions = ACTIVE.get(world);
        return sessions != null && sessions.containsKey(mannequin.getUuid());
    }

    private static void tick(ServerWorld world) {
        var sessions = ACTIVE.get(world);
        if (sessions == null) return;
        var entries = sessions.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var mannequin = world.getEntity(entry.getKey()) instanceof MannequinEntity entity ? entity : null;
            var session = entry.getValue();
            if (world.getTime() >= session.expiresAt) {
                if (mannequin != null) session.clear(mannequin);
                entries.remove();
                IdentityState.get(world.getServer()).finishVote(session.vote);
            } else if (mannequin != null) {
                session.sync(mannequin);
            } else {
                session.viewers.clear();
            }
        }
        if (sessions.isEmpty()) ACTIVE.remove(world);
    }

    private static final class Session {
        private final UUID owner;
        private final long expiresAt;
        private final PendingVote vote;
        private Set<ServerPlayerEntity> viewers = new HashSet<>();

        private Session(UUID owner, long expiresAt, PendingVote vote) {
            this.owner = owner;
            this.expiresAt = expiresAt;
            this.vote = vote;
        }

        private void sync(MannequinEntity mannequin) {
            var current = new HashSet<ServerPlayerEntity>();
            for (var player : PlayerLookup.tracking(mannequin)) {
                if ((owner.equals(player.getUuid()) || player.isCreative() || player.isSpectator())
                    && ServerPlayNetworking.canSend(player, Cuffs.ID)) {
                    current.add(player);
                    if (!viewers.contains(player)) send(player, mannequin, true);
                }
            }
            for (var previous : viewers) {
                if (!current.contains(previous)) send(previous, mannequin, false);
            }
            viewers = current;
        }

        private void clear(MannequinEntity mannequin) {
            for (var player : viewers) send(player, mannequin, false);
            viewers.clear();
        }

        private static void send(ServerPlayerEntity player, MannequinEntity mannequin, boolean active) {
            if (ServerPlayNetworking.canSend(player, Cuffs.ID)) {
                ServerPlayNetworking.send(player, new Cuffs(mannequin.getId(), mannequin.getUuid(), active));
            }
        }
    }
}
