package cn.blockforge.generated.pocketinspect;

import java.util.UUID;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Uuids;

public record PocketOpenData(UUID owner, int index, boolean canDeposit) {
    public static final PacketCodec<RegistryByteBuf, PocketOpenData> CODEC = PacketCodec.tuple(
        Uuids.PACKET_CODEC, PocketOpenData::owner,
        PacketCodecs.VAR_INT, PocketOpenData::index,
        PacketCodecs.BOOL, PocketOpenData::canDeposit,
        PocketOpenData::new
    );
}
