package cn.blockforge.generated.pocketinspect;

import java.util.UUID;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

public record SearchOpenPayload(UUID owner, String ownerName) implements CustomPayload {
    public static final CustomPayload.Id<SearchOpenPayload> ID =
        new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "search_open"));

    public static final PacketCodec<RegistryByteBuf, SearchOpenPayload> CODEC = PacketCodec.tuple(
        Uuids.PACKET_CODEC, SearchOpenPayload::owner,
        PacketCodecs.STRING, SearchOpenPayload::ownerName,
        SearchOpenPayload::new
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
