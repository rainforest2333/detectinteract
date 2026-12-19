package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.*;

import cn.blockforge.generated.pocketinspect.recorder.VoiceRecorder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

final class RecorderClient {
    private static final Map<UUID, Incoming> INCOMING = new HashMap<>();
    private static final Map<UUID, RecorderSound> PLAYING = new HashMap<>();

    private RecorderClient() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Open.ID, (packet, context) -> {
            var client = context.client();
            if (client.player != null && client.player.getStackInHand(packet.hand()).isOf(VoiceRecorder.ITEM)) {
                client.setScreen(new RecorderScreen(packet.session()));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Result.ID, (packet, context) -> {
            if (context.client().currentScreen instanceof RecorderScreen screen) screen.receive(packet);
        });
        ClientPlayNetworking.registerGlobalReceiver(Playback.ID, (packet, context) -> {
            ClientWorld world = context.client().world;
            if (world != null && INCOMING.size() < MAX_BROADCASTS && validSize(packet.size())
                && VoiceRecorder.validSettings(packet.volume(), packet.speed()) && packet.volume() > 0) {
                INCOMING.put(packet.broadcast(), new Incoming(world, packet));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(PlaybackChunk.ID, (packet, context) -> receive(context.client(), packet));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            INCOMING.values().removeIf(incoming -> incoming.world != client.world || --incoming.ticksLeft <= 0);
            PLAYING.values().removeIf(sound -> !client.getSoundManager().isPlaying(sound));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            INCOMING.clear();
            PLAYING.values().forEach(client.getSoundManager()::stop);
            PLAYING.clear();
        });
    }

    private static void receive(MinecraftClient client, PlaybackChunk packet) {
        Incoming incoming = INCOMING.get(packet.broadcast());
        if (incoming == null) return;
        byte[] chunk = packet.chunk();
        if (incoming.world != client.world || chunk.length == 0 || chunk.length > incoming.bytes.length - incoming.offset) {
            INCOMING.remove(packet.broadcast());
            return;
        }
        System.arraycopy(chunk, 0, incoming.bytes, incoming.offset, chunk.length);
        incoming.offset += chunk.length;
        incoming.ticksLeft = 20 * 5;
        if (incoming.offset < incoming.bytes.length) return;

        INCOMING.remove(packet.broadcast());
        Playback header = incoming.header;
        var sound = new RecorderSound(incoming.bytes, header.volume(), header.speed(), incoming.world, header.entity(), header.owner());
        if (sound.isDone()) return;
        RecorderSound previous = PLAYING.put(header.owner(), sound);
        if (previous != null) client.getSoundManager().stop(previous);
        client.getSoundManager().play(sound);
    }

    private static final class Incoming {
        final ClientWorld world;
        final Playback header;
        final byte[] bytes;
        int offset;
        int ticksLeft = 20 * 5;

        Incoming(ClientWorld world, Playback header) {
            this.world = world;
            this.header = header;
            bytes = new byte[header.size()];
        }
    }
}
