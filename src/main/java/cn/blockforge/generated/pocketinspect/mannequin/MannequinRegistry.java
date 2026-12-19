package cn.blockforge.generated.pocketinspect.mannequin;

import static cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.*;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.identity.IdentityState;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class MannequinRegistry {
    static final String TEXT = "gui.pocket_inspect.mannequin.";
    private static final Identifier ID = Identifier.of(DimdMod.MOD_ID, "mannequin");
    private static final Pattern NAME = Pattern.compile("[a-zA-Z0-9_]{1,16}");
    private static final Pattern UUID_HEX = Pattern.compile("[a-fA-F0-9]{32}");
    private static final Pattern UUID_DASHED = Pattern.compile("[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}");
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    public static final EntityType<MannequinEntity> TYPE = Registry.register(Registries.ENTITY_TYPE, ID,
        EntityType.Builder.create(MannequinEntity::new, SpawnGroup.MISC)
            .dimensions(0.6F, 1.8F).maxTrackingRange(8).trackingTickInterval(20).build(ID.toString()));
    public static final Item ITEM = Registry.register(Registries.ITEM, ID, new Item(new Item.Settings()) {
        @Override public ActionResult useOnBlock(ItemUsageContext context) {
            return place(new ItemPlacementContext(context));
        }
    });

    public static final Item HANDCUFFS = Registry.register(Registries.ITEM,
        Identifier.of(DimdMod.MOD_ID, "handcuffs"), new Item(new Item.Settings().maxCount(1)));

    private MannequinRegistry() {}

    public static void register() {
        MannequinPackets.register();
        MannequinHandcuffs.register();
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SESSIONS.remove(handler.player.getUuid()));
        ServerPlayNetworking.registerGlobalReceiver(Save.ID, (payload, context) -> save(context.player(), payload));
    }

    private static ActionResult place(ItemPlacementContext context) {
        var player = context.getPlayer();
        var world = context.getWorld();
        var pos = context.getBlockPos();
        if (player == null || !player.canModifyBlocks() || !world.canPlayerModifyAt(player, pos)
            || !player.canPlaceOn(pos, context.getSide(), context.getStack())) return ActionResult.FAIL;
        var mannequin = new MannequinEntity(TYPE, world);
        Vec3d feet = Vec3d.ofBottomCenter(pos);
        double dx = player.getX() - feet.x;
        double dz = player.getZ() - feet.z;
        float yaw = dx * dx + dz * dz < 1.0E-4 ? player.getYaw() + 180.0F
            : (float) Math.toDegrees(MathHelper.atan2(-dx, dz));
        mannequin.refreshPositionAndAngles(feet.x, feet.y, feet.z, MathHelper.wrapDegrees(yaw), 0.0F);
        var box = mannequin.getBoundingBox();
        if (!world.getWorldBorder().contains(box) || !world.isSpaceEmpty(mannequin, box)
            || !world.getOtherEntities(mannequin, box, entity -> !entity.isSpectator() && entity.canHit()).isEmpty()) {
            return ActionResult.FAIL;
        }
        if (world instanceof ServerWorld serverWorld) {
            if (!serverWorld.spawnEntity(mannequin)) return ActionResult.FAIL;
            world.playSound(null, pos, SoundEvents.ENTITY_ARMOR_STAND_PLACE, SoundCategory.BLOCKS, 0.75F, 1.0F);
            if (!player.isCreative()) context.getStack().decrement(1);
        }
        return ActionResult.success(world.isClient);
    }

    static void open(ServerPlayerEntity player, MannequinEntity mannequin) {
        if (!canEdit(player, mannequin) || !ServerPlayNetworking.canSend(player, Open.ID)) return;
        var previous = SESSIONS.get(player.getUuid());
        if (previous != null && previous.busy) {
            player.sendMessage(Text.translatable(TEXT + "looking_up"), true);
            return;
        }
        var session = new Session(mannequin.getUuid(), mannequin.skin(), player.getServerWorld().getTime());
        SESSIONS.put(player.getUuid(), session);
        NbtCompound skin = mannequin.skin();
        var identities = IdentityState.get(player.getServerWorld().getServer());
        var identity = identities.identity(identities.boundPlayer(mannequin.getUuid()));
        ServerPlayNetworking.send(player, new Open(session.token, skin.getInt("Source"),
            skin.getString("Account"), skin.getInt("Arms"), identity == null ? "" : identity.role()));
    }

    private static void save(ServerPlayerEntity player, Save payload) {
        UUID playerId = player.getUuid();
        var session = SESSIONS.get(playerId);
        if (session == null || !session.token.equals(payload.token()) || session.busy) return;
        var world = player.getServerWorld();
        if (!(world.getEntity(session.target) instanceof MannequinEntity mannequin) || !canEdit(player, mannequin)
            || mannequin.skin() != session.original || world.getTime() - session.openedAt > 20 * 60 * 10) {
            SESSIONS.remove(playerId);
            send(player, session, UNAVAILABLE);
            return;
        }
        if (payload.arms() < AUTO || payload.arms() > SLIM
            || payload.source() < KEEP || payload.source() > STEVE
            || payload.pixels().length != (payload.source() == LOCAL ? PIXEL_BYTES : 0)) {
            send(player, session, INVALID);
            return;
        }
        NbtCompound skin = payload.source() == KEEP ? mannequin.skin().copy() : new NbtCompound();
        skin.putInt("Arms", payload.arms());
        if (payload.source() != KEEP) skin.putInt("Source", payload.source());
        if (payload.source() == LOCAL) skin.putByteArray("Pixels", payload.pixels());
        if (payload.source() != ACCOUNT) {
            finish(player, mannequin, session, skin);
            return;
        }

        String account = payload.account().strip();
        var lookup = findProfile(account);
        if (lookup == null) {
            send(player, session, INVALID);
            return;
        }
        session.busy = true;
        lookup.copy().orTimeout(15, TimeUnit.SECONDS).whenComplete((profile, failure) -> world.getServer().execute(() -> {
            if (SESSIONS.get(playerId) != session) return;
            session.busy = false;
            if (!canEdit(player, mannequin) || mannequin.skin() != session.original) {
                SESSIONS.remove(playerId);
                send(player, session, UNAVAILABLE);
                return;
            }
            if (failure != null || profile.isEmpty()) {
                send(player, session, NOT_FOUND);
                return;
            }
            var resolved = profile.get();
            var encoded = ProfileComponent.CODEC.encodeStart(NbtOps.INSTANCE, new ProfileComponent(resolved)).result();
            if (encoded.isEmpty()) {
                send(player, session, NOT_FOUND);
                return;
            }
            skin.put("Profile", encoded.get());
            skin.putString("Account", resolved.getName() == null || resolved.getName().isBlank() ? account : resolved.getName());
            finish(player, mannequin, session, skin);
        }));
    }

    private static CompletableFuture<Optional<GameProfile>> findProfile(String account) {
        if (NAME.matcher(account).matches()) return SkullBlockEntity.fetchProfileByName(account);
        if (UUID_HEX.matcher(account).matches()) {
            account = account.substring(0, 8) + "-" + account.substring(8, 12) + "-" + account.substring(12, 16)
                + "-" + account.substring(16, 20) + "-" + account.substring(20);
        }
        return UUID_DASHED.matcher(account).matches() ? SkullBlockEntity.fetchProfileByUuid(UUID.fromString(account)) : null;
    }

    public static MannequinEntity bindingTarget(ServerPlayerEntity player, UUID token) {
        var session = SESSIONS.get(player.getUuid());
        if (session == null || session.busy || !session.token.equals(token)) return null;
        var world = player.getServerWorld();
        if (world.getTime() - session.openedAt > 20 * 60 * 10
            || !(world.getEntity(session.target) instanceof MannequinEntity mannequin)
            || !canEdit(player, mannequin) || MannequinHandcuffs.isActive(world, mannequin)) return null;
        return mannequin;
    }

    private static boolean canEdit(ServerPlayerEntity player, MannequinEntity mannequin) {
        return player.isAlive() && !player.isSpectator() && player.getWorld() == mannequin.getWorld()
            && !mannequin.isRemoved() && player.canInteractWithEntity(mannequin, 0.0);
    }

    private static void finish(ServerPlayerEntity player, MannequinEntity mannequin, Session session, NbtCompound skin) {
        mannequin.setSkin(skin);
        SESSIONS.remove(player.getUuid());
        send(player, session, SAVED);
    }

    private static void send(ServerPlayerEntity player, Session session, int status) {
        ServerPlayNetworking.send(player, new Result(session.token, status));
    }

    private static final class Session {
        private final UUID token = UUID.randomUUID();
        private final UUID target;
        private final NbtCompound original;
        private final long openedAt;
        private boolean busy;

        private Session(UUID target, NbtCompound original, long openedAt) {
            this.target = target;
            this.original = original;
            this.openedAt = openedAt;
        }
    }
}
