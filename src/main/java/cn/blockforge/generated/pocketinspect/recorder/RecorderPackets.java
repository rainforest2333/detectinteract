package cn.blockforge.generated.pocketinspect.recorder;

import cn.blockforge.generated.pocketinspect.DimdMod;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

public final class RecorderPackets {
    public static final int SAMPLE_RATE = 24_000;
    public static final int MAX_SECONDS = 120;
    public static final int MAX_BYTES = SAMPLE_RATE * 2 * MAX_SECONDS;
    public static final int CHUNK = 24 * 1024;
    public static final int CHUNKS_PER_TICK = 4;
    public static final int RANGE = 6;
    public static final int MAX_BROADCASTS = 8;

    private RecorderPackets() {}

    public static boolean validSize(int size) {
        return size > 0 && size <= MAX_BYTES && size % 2 == 0;
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Open.ID, Open.CODEC);
        PayloadTypeRegistry.playS2C().register(Result.ID, Result.CODEC);
        PayloadTypeRegistry.playS2C().register(Playback.ID, Playback.CODEC);
        PayloadTypeRegistry.playS2C().register(PlaybackChunk.ID, PlaybackChunk.CODEC);
        PayloadTypeRegistry.playC2S().register(Configure.ID, Configure.CODEC);
        PayloadTypeRegistry.playC2S().register(Upload.ID, Upload.CODEC);
        PayloadTypeRegistry.playC2S().register(Cancel.ID, Cancel.CODEC);
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String path) {
        return new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, path));
    }

    public enum Status { READY, SAVED, INVALID, IO }

    public record Open(UUID session, Hand hand) implements CustomPayload {
        public static final Id<Open> ID = id("recorder_open");
        public static final PacketCodec<RegistryByteBuf, Open> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.session);
            buf.writeEnumConstant(data.hand);
        }, buf -> new Open(buf.readUuid(), buf.readEnumConstant(Hand.class)));
        @Override public Id<Open> getId() { return ID; }
    }

    public record Result(UUID session, Status status) implements CustomPayload {
        public static final Id<Result> ID = id("recorder_result");
        public static final PacketCodec<RegistryByteBuf, Result> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.session);
            buf.writeEnumConstant(data.status);
        }, buf -> new Result(buf.readUuid(), buf.readEnumConstant(Status.class)));
        @Override public Id<Result> getId() { return ID; }
    }

    public record Configure(UUID session, int size, int volume, int speed) implements CustomPayload {
        public static final Id<Configure> ID = id("recorder_configure");
        public static final PacketCodec<RegistryByteBuf, Configure> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.session);
            buf.writeVarInt(data.size);
            buf.writeVarInt(data.volume);
            buf.writeVarInt(data.speed);
        }, buf -> new Configure(buf.readUuid(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        @Override public Id<Configure> getId() { return ID; }
    }

    public record Upload(UUID session, byte[] chunk) implements CustomPayload {
        public static final Id<Upload> ID = id("recorder_upload");
        public static final PacketCodec<RegistryByteBuf, Upload> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.session);
            buf.writeByteArray(data.chunk);
        }, buf -> new Upload(buf.readUuid(), buf.readByteArray(CHUNK)));
        @Override public Id<Upload> getId() { return ID; }
    }

    public record Cancel(UUID session) implements CustomPayload {
        public static final Id<Cancel> ID = id("recorder_cancel");
        public static final PacketCodec<RegistryByteBuf, Cancel> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.session);
        }, buf -> new Cancel(buf.readUuid()));
        @Override public Id<Cancel> getId() { return ID; }
    }

    public record Playback(UUID broadcast, int entity, UUID owner, int size, int volume, int speed) implements CustomPayload {
        public static final Id<Playback> ID = id("recorder_playback");
        public static final PacketCodec<RegistryByteBuf, Playback> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.broadcast);
            buf.writeVarInt(data.entity);
            buf.writeUuid(data.owner);
            buf.writeVarInt(data.size);
            buf.writeVarInt(data.volume);
            buf.writeVarInt(data.speed);
        }, buf -> new Playback(buf.readUuid(), buf.readVarInt(), buf.readUuid(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        @Override public Id<Playback> getId() { return ID; }
    }

    public record PlaybackChunk(UUID broadcast, byte[] chunk) implements CustomPayload {
        public static final Id<PlaybackChunk> ID = id("recorder_playback_chunk");
        public static final PacketCodec<RegistryByteBuf, PlaybackChunk> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeUuid(data.broadcast);
            buf.writeByteArray(data.chunk);
        }, buf -> new PlaybackChunk(buf.readUuid(), buf.readByteArray(CHUNK)));
        @Override public Id<PlaybackChunk> getId() { return ID; }
    }
}
