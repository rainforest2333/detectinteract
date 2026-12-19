package cn.blockforge.generated.pocketinspect.identity;

import java.util.List;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

public final class IdentityPackets {
    public static final int PAGE_SIZE = 5;
    public static final int ROLE_MAX = 32;
    public static final int ADMIN = 0, BIND = 1, TOTALS = 2, VOTERS = 3, RESET_IDENTITIES = 4, RESET_VOTES = 5;
    public static final int OK = 0, INVALID_ROLE = 1, PLAYER_NOT_FOUND = 2, UNAVAILABLE = 3;
    public static final UUID NONE = new UUID(0, 0);

    private IdentityPackets() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(OpenAdmin.ID, OpenAdmin.CODEC);
        PayloadTypeRegistry.playS2C().register(Label.ID, Label.CODEC);
        PayloadTypeRegistry.playS2C().register(Page.ID, Page.CODEC);
        PayloadTypeRegistry.playS2C().register(Notice.ID, Notice.CODEC);
        PayloadTypeRegistry.playC2S().register(Register.ID, Register.CODEC);
        PayloadTypeRegistry.playC2S().register(Query.ID, Query.CODEC);
        PayloadTypeRegistry.playC2S().register(Bind.ID, Bind.CODEC);
        PayloadTypeRegistry.playC2S().register(Reset.ID, Reset.CODEC);
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String name) {
        return new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "identity_" + name));
    }

    public record OpenAdmin() implements CustomPayload {
        public static final OpenAdmin INSTANCE = new OpenAdmin();
        public static final Id<OpenAdmin> ID = id("admin");
        static final PacketCodec<RegistryByteBuf, OpenAdmin> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<OpenAdmin> getId() { return ID; }
    }

    public record Label(UUID player, String role) implements CustomPayload {
        public static final Id<Label> ID = id("label");
        static final PacketCodec<RegistryByteBuf, Label> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Label::player, PacketCodecs.string(ROLE_MAX), Label::role, Label::new);
        @Override public Id<Label> getId() { return ID; }
    }

    public record Reset(int kind, UUID request) implements CustomPayload {
        public static final Id<Reset> ID = id("reset");
        static final PacketCodec<RegistryByteBuf, Reset> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, Reset::kind, Uuids.PACKET_CODEC, Reset::request, Reset::new);
        @Override public Id<Reset> getId() { return ID; }
    }

    public record Register(String player, String role) implements CustomPayload {
        public static final Id<Register> ID = id("register");
        static final PacketCodec<RegistryByteBuf, Register> CODEC = PacketCodec.tuple(
            PacketCodecs.string(36), Register::player, PacketCodecs.string(ROLE_MAX), Register::role, Register::new);
        @Override public Id<Register> getId() { return ID; }
    }

    public record Query(UUID request, int kind, UUID subject, int index) implements CustomPayload {
        public static final Id<Query> ID = id("query");
        static final PacketCodec<RegistryByteBuf, Query> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Query::request, PacketCodecs.VAR_INT, Query::kind,
            Uuids.PACKET_CODEC, Query::subject, PacketCodecs.VAR_INT, Query::index, Query::new);
        @Override public Id<Query> getId() { return ID; }
    }

    public record Bind(UUID token, UUID player) implements CustomPayload {
        public static final Id<Bind> ID = id("bind");
        static final PacketCodec<RegistryByteBuf, Bind> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Bind::token, Uuids.PACKET_CODEC, Bind::player, Bind::new);
        @Override public Id<Bind> getId() { return ID; }
    }

    public record Row(UUID player, String account, String role, long votes) {
        private static final PacketCodec<RegistryByteBuf, Row> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Row::player, PacketCodecs.string(16), Row::account,
            PacketCodecs.string(ROLE_MAX), Row::role, PacketCodecs.VAR_LONG, Row::votes, Row::new);
    }

    public record Page(UUID request, int index, boolean more, int status, List<Row> rows) implements CustomPayload {
        public static final Id<Page> ID = id("page");
        static final PacketCodec<RegistryByteBuf, Page> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, Page::request, PacketCodecs.VAR_INT, Page::index, PacketCodecs.BOOL, Page::more,
            PacketCodecs.VAR_INT, Page::status, Row.CODEC.collect(PacketCodecs.toList(PAGE_SIZE)), Page::rows, Page::new);
        @Override public Id<Page> getId() { return ID; }
    }

    public record Notice(int kind, UUID token, int status) implements CustomPayload {
        public static final Id<Notice> ID = id("notice");
        static final PacketCodec<RegistryByteBuf, Notice> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, Notice::kind, Uuids.PACKET_CODEC, Notice::token,
            PacketCodecs.VAR_INT, Notice::status, Notice::new);
        @Override public Id<Notice> getId() { return ID; }
    }
}
