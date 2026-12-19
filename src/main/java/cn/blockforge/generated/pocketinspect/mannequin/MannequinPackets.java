package cn.blockforge.generated.pocketinspect.mannequin;

import java.util.UUID;
import cn.blockforge.generated.pocketinspect.DimdMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

public final class MannequinPackets {
    public static final int PIXEL_BYTES = 64 * 64 * 4;
    public static final int KEEP = 0, ACCOUNT = 1, LOCAL = 2, STEVE = 3;
    public static final int AUTO = 0, WIDE = 1, SLIM = 2;
    public static final int SAVED = 0, NOT_FOUND = 1, UNAVAILABLE = 2, INVALID = 3;

    private MannequinPackets() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(Open.ID, Open.CODEC);
        PayloadTypeRegistry.playC2S().register(Save.ID, Save.CODEC);
        PayloadTypeRegistry.playS2C().register(Result.ID, Result.CODEC);
        PayloadTypeRegistry.playS2C().register(Cuffs.ID, Cuffs.CODEC);
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String name) {
        return new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "mannequin_" + name));
    }

    public record Open(UUID token, int source, String account, int arms, String role) implements CustomPayload {
        public static final Id<Open> ID = id("open");
        public static final PacketCodec<RegistryByteBuf, Open> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Open::token, PacketCodecs.VAR_INT, Open::source,
            PacketCodecs.string(36), Open::account, PacketCodecs.VAR_INT, Open::arms,
            PacketCodecs.string(cn.blockforge.generated.pocketinspect.identity.IdentityPackets.ROLE_MAX), Open::role, Open::new);
        @Override public Id<Open> getId() { return ID; }
    }

    public record Save(UUID token, int source, String account, int arms, byte[] pixels) implements CustomPayload {
        public static final Id<Save> ID = id("save");
        public static final PacketCodec<RegistryByteBuf, Save> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Save::token, PacketCodecs.VAR_INT, Save::source,
            PacketCodecs.string(36), Save::account, PacketCodecs.VAR_INT, Save::arms,
            PacketCodecs.byteArray(PIXEL_BYTES), Save::pixels, Save::new);
        @Override public Id<Save> getId() { return ID; }
    }

    public record Cuffs(int entityId, UUID entityUuid, boolean active) implements CustomPayload {
        public static final Id<Cuffs> ID = id("cuffs");
        public static final PacketCodec<RegistryByteBuf, Cuffs> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, Cuffs::entityId, Uuids.PACKET_CODEC, Cuffs::entityUuid,
            PacketCodecs.BOOL, Cuffs::active, Cuffs::new);
        @Override public Id<Cuffs> getId() { return ID; }
    }

    public record Result(UUID token, int status) implements CustomPayload {
        public static final Id<Result> ID = id("result");
        public static final PacketCodec<RegistryByteBuf, Result> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Result::token, PacketCodecs.VAR_INT, Result::status, Result::new);
        @Override public Id<Result> getId() { return ID; }
    }
}
