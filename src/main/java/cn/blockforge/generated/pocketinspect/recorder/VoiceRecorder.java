package cn.blockforge.generated.pocketinspect.recorder;

import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.*;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.World;

public final class VoiceRecorder extends Item {
    public static final Identifier ID = Identifier.of(DimdMod.MOD_ID, "voice_recorder");
    public static final VoiceRecorder ITEM = Registry.register(Registries.ITEM, ID, new VoiceRecorder());
    private static final String RECORDING = "DetectRecording";
    private static final int UPLOAD_TIMEOUT = 20 * 30;
    private static final int SETUP_TIMEOUT = 20 * 60 * 30;
    private static final int MAX_UPLOADS = 8;
    private static final Map<UUID, Setup> SETUPS = new HashMap<>();
    private static final Map<UUID, Broadcast> BROADCASTS = new HashMap<>();

    private VoiceRecorder() {
        super(new Settings().maxCount(1));
    }

    public static void register() {
        RecorderPackets.register();
        ServerPlayNetworking.registerGlobalReceiver(Configure.ID, (packet, context) -> configure(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(Upload.ID, (packet, context) -> upload(context.server(), context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(Cancel.ID, (packet, context) -> {
            UUID player = context.player().getUuid();
            Setup setup = SETUPS.get(player);
            if (setup != null && setup.id.equals(packet.session())) SETUPS.remove(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID player = handler.player.getUuid();
            SETUPS.remove(player);
            BROADCASTS.remove(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(VoiceRecorder::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SETUPS.clear();
            BROADCASTS.clear();
        });
    }

    @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user instanceof ServerPlayerEntity player && player.isAlive() && !player.isSpectator()) {
            NbtComponent data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT);
            if (data.contains(RECORDING)) {
                broadcast(player, data.copyNbt());
            } else if (ServerPlayNetworking.canSend(player, Open.ID) && ServerPlayNetworking.canSend(player, Result.ID)) {
                var setup = new Setup(player, hand, stack);
                SETUPS.put(player.getUuid(), setup);
                ServerPlayNetworking.send(player, new Open(setup.id, hand));
            }
        }
        return TypedActionResult.success(stack, world.isClient());
    }

    private static void configure(ServerPlayerEntity player, Configure packet) {
        Setup setup = SETUPS.get(player.getUuid());
        if (setup == null || !setup.id.equals(packet.session())) return;
        if (!setup.valid() || setup.bytes != null || !validSize(packet.size())
            || !validSettings(packet.volume(), packet.speed())) {
            reject(player, setup, Status.INVALID);
            return;
        }
        long active = SETUPS.values().stream().filter(entry -> entry.bytes != null).count();
        if (active >= MAX_UPLOADS) {
            reject(player, setup, Status.IO);
            return;
        }
        setup.bytes = new byte[packet.size()];
        setup.volume = packet.volume();
        setup.speed = packet.speed();
        setup.ticksLeft = UPLOAD_TIMEOUT;
        ServerPlayNetworking.send(player, new Result(setup.id, Status.READY));
    }

    private static void upload(MinecraftServer server, ServerPlayerEntity player, Upload packet) {
        Setup setup = SETUPS.get(player.getUuid());
        if (setup == null || !setup.id.equals(packet.session())) return;
        byte[] chunk = packet.chunk();
        if (!setup.valid() || setup.bytes == null || chunk.length == 0
            || chunk.length > setup.bytes.length - setup.offset || setup.chunksThisTick >= CHUNKS_PER_TICK * 4) {
            reject(player, setup, Status.INVALID);
            return;
        }
        setup.chunksThisTick++;
        System.arraycopy(chunk, 0, setup.bytes, setup.offset, chunk.length);
        setup.offset += chunk.length;
        setup.ticksLeft = UPLOAD_TIMEOUT;
        if (setup.offset != setup.bytes.length) return;

        UUID id = setup.id;
        Path path = recordingPath(server, id);
        try {
            Files.createDirectories(path.getParent());
            Files.write(path, setup.bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            DimdMod.LOGGER.warn("Could not save voice recording {}", id, e);
            reject(player, setup, Status.IO);
            return;
        }
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, setup.stack, nbt -> {
            nbt.putUuid(RECORDING, id);
            nbt.putInt("DetectRecordingSize", setup.bytes.length);
            nbt.putInt("DetectVolume", setup.volume);
            nbt.putInt("DetectSpeed", setup.speed);
        });
        player.getInventory().markDirty();
        reject(player, setup, Status.SAVED);
    }

    private static void reject(ServerPlayerEntity player, Setup setup, Status status) {
        SETUPS.remove(player.getUuid(), setup);
        ServerPlayNetworking.send(player, new Result(setup.id, status));
    }

    private static void broadcast(ServerPlayerEntity source, NbtCompound data) {
        if (source.getItemCooldownManager().isCoolingDown(ITEM) || BROADCASTS.containsKey(source.getUuid())) return;
        if (BROADCASTS.size() >= MAX_BROADCASTS) {
            source.sendMessage(Text.translatable("gui.pocket_inspect.recorder.busy"), true);
            return;
        }
        MinecraftServer server = source.getServer();
        int size = data.getInt("DetectRecordingSize");
        int volume = data.getInt("DetectVolume");
        int speed = data.getInt("DetectSpeed");
        if (server == null || !validSize(size) || !validSettings(volume, speed) || !data.containsUuid(RECORDING)) return;
        if (volume == 0) return;

        List<ServerPlayerEntity> listeners = source.getServerWorld().getPlayers(player -> inRange(source, player)
            && ServerPlayNetworking.canSend(player, Playback.ID) && ServerPlayNetworking.canSend(player, PlaybackChunk.ID));
        if (listeners.isEmpty()) return;
        UUID recording = data.getUuid(RECORDING);
        byte[] bytes;
        try (var stream = Files.newInputStream(recordingPath(server, recording))) {
            bytes = stream.readNBytes(size + 1);
            if (bytes.length != size) throw new IOException("Recording length mismatch");
        } catch (IOException e) {
            DimdMod.LOGGER.warn("Could not read voice recording {}", recording, e);
            source.sendMessage(Text.translatable("gui.pocket_inspect.recorder.io"), true);
            return;
        }
        var header = new Playback(UUID.randomUUID(), source.getId(), source.getUuid(), bytes.length, volume, speed);
        listeners.forEach(player -> ServerPlayNetworking.send(player, header));
        BROADCASTS.put(source.getUuid(), new Broadcast(source, header.broadcast(), bytes, listeners));
        source.getItemCooldownManager().set(ITEM, 20);
    }

    private static void tick(MinecraftServer server) {
        var setups = SETUPS.values().iterator();
        while (setups.hasNext()) {
            var setup = setups.next();
            setup.chunksThisTick = 0;
            if (!setup.valid() || --setup.ticksLeft <= 0) {
                setups.remove();
                ServerPlayNetworking.send(setup.player, new Result(setup.id, Status.INVALID));
            }
        }
        var broadcasts = BROADCASTS.values().iterator();
        while (broadcasts.hasNext()) {
            var broadcast = broadcasts.next();
            broadcast.listeners.removeIf(player -> server.getPlayerManager().getPlayer(player.getUuid()) != player
                || !inRange(broadcast.source, player));
            if (broadcast.listeners.isEmpty() || !broadcast.source.isAlive() || broadcast.tick()) broadcasts.remove();
        }
    }

    private static boolean inRange(ServerPlayerEntity source, ServerPlayerEntity listener) {
        return listener.isAlive() && listener.getWorld() == source.getWorld()
            && source.squaredDistanceTo(listener) <= RANGE * RANGE;
    }

    public static boolean validSettings(int volume, int speed) {
        return volume >= 0 && volume <= 100 && speed >= 50 && speed <= 150;
    }

    private static boolean validSize(int size) { return RecorderPackets.validSize(size); }

    private static Path recordingPath(MinecraftServer server, UUID id) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("detectinteract_recordings").resolve(id + ".pcm");
    }

    private static final class Setup {
        final UUID id = UUID.randomUUID();
        final ServerPlayerEntity player;
        final Hand hand;
        final ItemStack stack;
        byte[] bytes;
        int offset;
        int volume;
        int speed;
        int chunksThisTick;
        int ticksLeft = SETUP_TIMEOUT;

        Setup(ServerPlayerEntity player, Hand hand, ItemStack stack) {
            this.player = player;
            this.hand = hand;
            this.stack = stack;
        }

        boolean valid() {
            return player.isAlive() && !player.isSpectator() && player.getStackInHand(hand) == stack && !stack.isEmpty()
                && !stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).contains(RECORDING);
        }
    }

    private static final class Broadcast {
        final ServerPlayerEntity source;
        final UUID id;
        final byte[] bytes;
        final List<ServerPlayerEntity> listeners;
        int offset;

        Broadcast(ServerPlayerEntity source, UUID id, byte[] bytes, List<ServerPlayerEntity> listeners) {
            this.source = source;
            this.id = id;
            this.bytes = bytes;
            this.listeners = new ArrayList<>(listeners);
        }

        boolean tick() {
            for (int i = 0; i < CHUNKS_PER_TICK && offset < bytes.length; i++) {
                int end = Math.min(offset + CHUNK, bytes.length);
                var payload = new PlaybackChunk(id, Arrays.copyOfRange(bytes, offset, end));
                listeners.forEach(player -> ServerPlayNetworking.send(player, payload));
                offset = end;
            }
            return offset == bytes.length;
        }
    }
}
