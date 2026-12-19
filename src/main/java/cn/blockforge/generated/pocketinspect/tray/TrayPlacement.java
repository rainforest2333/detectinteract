package cn.blockforge.generated.pocketinspect.tray;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import cn.blockforge.generated.pocketinspect.DimdMod;

public final class TrayPlacement {
    public static final float PLAYER_RENDER_SCALE = 0.9375f;
    public static final float CENTER_Z = -7.7f / 16;
    public static final float STAND_Y = 3.6f / 16;
    public static final float SNEAK_Y = 6.8f / 16;
    public static final double STAND_HEIGHT = (1.501 - STAND_Y) * PLAYER_RENDER_SCALE;
    public static final double SNEAK_HEIGHT = (1.501 - SNEAK_Y) * PLAYER_RENDER_SCALE - 0.125;

    private TrayPlacement() { }

    public record Take(int entityId, double x, double y, double z) implements CustomPayload {
        public static final Id<Take> ID = new Id<>(Identifier.of(DimdMod.MOD_ID, "take_tray_gold"));
        public static final PacketCodec<RegistryByteBuf, Take> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, Take::entityId, PacketCodecs.DOUBLE, Take::x,
            PacketCodecs.DOUBLE, Take::y, PacketCodecs.DOUBLE, Take::z, Take::new);

        public Take(int entityId, Vec3d hit) {
            this(entityId, hit.x, hit.y, hit.z);
        }

        @Override
        public Id<Take> getId() {
            return ID;
        }
    }
}
