package cn.blockforge.generated.pocketinspect;

import java.util.UUID;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

public record SelectPocketPayload(UUID owner, int index) implements CustomPayload {
    public static final CustomPayload.Id<SelectPocketPayload> ID =
        new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "select_pocket"));

    public static final PacketCodec<RegistryByteBuf, SelectPocketPayload> CODEC = PacketCodec.tuple(
        Uuids.PACKET_CODEC, SelectPocketPayload::owner,
        PacketCodecs.VAR_INT, SelectPocketPayload::index,
        SelectPocketPayload::new
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
