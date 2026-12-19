package cn.blockforge.generated.pocketinspect.identity;

import static cn.blockforge.generated.pocketinspect.identity.IdentityPackets.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class IdentityAdmin {
    private IdentityAdmin() {}

    public static void register() {
        IdentityPackets.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
            CommandManager.literal("admin")
                .requires(source -> source.getEntity() instanceof ServerPlayerEntity player && canAdmin(player))
                .executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    if (!send(player, OpenAdmin.INSTANCE)) {
                        context.getSource().sendError(Text.translatable("gui.pocket_inspect.identity.unavailable"));
                        return 0;
                    }
                    return 1;
                })));
        ServerPlayNetworking.registerGlobalReceiver(Register.ID, (payload, context) -> registerIdentity(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(Query.ID, (payload, context) -> page(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(Bind.ID, (payload, context) -> bind(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(Reset.ID, (payload, context) -> reset(context.player(), payload));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var state = IdentityState.get(server);
            var joining = handler.player;
            for (var player : server.getPlayerManager().getPlayerList()) {
                var identity = state.identity(player.getUuid());
                if (identity != null && player != joining) send(joining, new Label(identity.player(), identity.role()));
            }
            var identity = state.identity(joining.getUuid());
            if (identity != null) {
                state.register(identity.player(), joining.getGameProfile().getName(), identity.role());
                broadcastLabel(joining, identity.role());
            }
        });
    }

    private static boolean canAdmin(ServerPlayerEntity player) {
        return player.getServerWorld().getServer().getPlayerManager().isOperator(player.getGameProfile());
    }

    private static void registerIdentity(ServerPlayerEntity admin, Register payload) {
        int status = UNAVAILABLE;
        if (canAdmin(admin)) {
            String role = payload.role().strip();
            if (role.isBlank() || role.length() > ROLE_MAX || role.indexOf('§') >= 0
                || role.codePoints().anyMatch(code -> Character.isISOControl(code) || Character.getType(code) == Character.FORMAT)) {
                status = INVALID_ROLE;
            } else {
                var manager = admin.getServerWorld().getServer().getPlayerManager();
                String account = payload.player().strip();
                var target = manager.getPlayer(account);
                if (target == null) {
                    UUID parsed = parseUuid(account);
                    if (parsed != null) target = manager.getPlayer(parsed);
                }
                if (target == null) {
                    status = PLAYER_NOT_FOUND;
                } else {
                    IdentityState.get(admin.getServerWorld().getServer()).register(
                        target.getUuid(), target.getGameProfile().getName(), role);
                    broadcastLabel(target, role);
                    status = OK;
                }
            }
        }
        send(admin, new Notice(ADMIN, NONE, status));
    }

    private static void reset(ServerPlayerEntity admin, Reset payload) {
        int kind = payload.kind();
        if (NONE.equals(payload.request()) || (kind != RESET_IDENTITIES && kind != RESET_VOTES)) return;
        if (!canAdmin(admin)) {
            send(admin, new Notice(kind, payload.request(), UNAVAILABLE));
            return;
        }
        var server = admin.getServerWorld().getServer();
        var state = IdentityState.get(server);
        if (kind == RESET_IDENTITIES) state.resetIdentities();
        else state.resetVotes();
        var update = new Notice(kind, NONE, OK);
        for (var player : server.getPlayerManager().getPlayerList()) send(player, update);
        send(admin, new Notice(kind, payload.request(), OK));
    }

    private static UUID parseUuid(String value) {
        if (value.length() == 32) value = value.substring(0, 8) + "-" + value.substring(8, 12) + "-"
            + value.substring(12, 16) + "-" + value.substring(16, 20) + "-" + value.substring(20);
        if (value.length() != 36) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void page(ServerPlayerEntity player, Query query) {
        if (!ServerPlayNetworking.canSend(player, Page.ID)) return;
        var state = IdentityState.get(player.getServerWorld().getServer());
        int kind = query.kind();
        boolean allowed = switch (kind) {
            case BIND -> MannequinRegistry.bindingTarget(player, query.subject()) != null;
            case TOTALS -> canAdmin(player);
            case VOTERS -> canAdmin(player) && state.identity(query.subject()) != null;
            default -> false;
        };
        if (!allowed) {
            send(player, new Page(query.request(), 0, false, UNAVAILABLE, List.of()));
            return;
        }
        Map<UUID, Long> voters = kind == VOTERS ? state.voters(query.subject()) : Map.of();
        var identities = state.identities();
        if (kind == VOTERS) identities = identities.stream().filter(identity -> voters.containsKey(identity.player())).toList();
        int maxPage = Math.max(0, (identities.size() - 1) / PAGE_SIZE);
        int page = Math.clamp(query.index(), 0, maxPage);
        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, identities.size());
        var rows = identities.subList(start, end).stream().map(identity -> {
            long count = switch (kind) {
                case TOTALS -> state.voters(identity.player()).values().stream().mapToLong(Long::longValue).sum();
                case VOTERS -> voters.get(identity.player());
                default -> 0L;
            };
            return new Row(identity.player(), identity.account(), identity.role(), count);
        }).toList();
        send(player, new Page(query.request(), page, page < maxPage, OK, rows));
    }

    private static void bind(ServerPlayerEntity player, Bind payload) {
        var state = IdentityState.get(player.getServerWorld().getServer());
        var mannequin = MannequinRegistry.bindingTarget(player, payload.token());
        int status = UNAVAILABLE;
        var identity = state.identity(payload.player());
        if (mannequin != null && identity != null) {
            state.bind(mannequin.getUuid(), identity.player());
            status = OK;
        }
        send(player, new Notice(BIND, payload.token(), status));
    }

    private static void broadcastLabel(ServerPlayerEntity target, String role) {
        var label = new Label(target.getUuid(), role);
        for (var viewer : target.getServerWorld().getServer().getPlayerManager().getPlayerList()) send(viewer, label);
    }

    private static boolean send(ServerPlayerEntity player, CustomPayload payload) {
        if (!ServerPlayNetworking.canSend(player, payload.getId())) return false;
        ServerPlayNetworking.send(player, payload);
        return true;
    }
}
