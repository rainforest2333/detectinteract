package cn.blockforge.generated.pocketinspect;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SearchClosePayload() implements CustomPayload {
    public static final SearchClosePayload INSTANCE = new SearchClosePayload();
    public static final CustomPayload.Id<SearchClosePayload> ID =
        new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "search_close"));
    public static final PacketCodec<RegistryByteBuf, SearchClosePayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
