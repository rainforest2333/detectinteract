package cn.blockforge.generated.pocketinspect.safe;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SubmitSafePinPayload(int syncId, String pin) implements CustomPayload {
    public static final Id<SubmitSafePinPayload> ID = new Id<>(Identifier.of(DimdMod.MOD_ID, "submit_safe_pin"));
    public static final PacketCodec<RegistryByteBuf, SubmitSafePinPayload> CODEC = PacketCodec.tuple(
        PacketCodecs.VAR_INT, SubmitSafePinPayload::syncId,
        PacketCodecs.string(SafeRegistry.MAX_PIN_LENGTH), SubmitSafePinPayload::pin,
        SubmitSafePinPayload::new
    );

    @Override
    public Id<SubmitSafePinPayload> getId() {
        return ID;
    }
}
