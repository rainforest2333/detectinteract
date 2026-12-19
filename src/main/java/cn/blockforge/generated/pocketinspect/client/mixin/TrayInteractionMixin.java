package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import cn.blockforge.generated.pocketinspect.tray.TrayPlacement;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class TrayInteractionMixin {
    @Inject(method = "doItemUse", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/MinecraftClient;itemUseCooldown:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER),
        cancellable = true)
    private void pocketInspect$takeTrayGold(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        ClientPlayerEntity player = client.player;
        Entity camera = client.getCameraEntity();
        if (client.world == null || player == null || camera != player || !player.isAlive() || player.isSpectator()
            || player.isSneaking() || player.isRiding() || !ClientPlayNetworking.canSend(TrayPlacement.Take.ID)) return;

        float tickDelta = client.getRenderTickCounter().getTickDelta(true);
        Vec3d eye = player.getCameraPosVec(tickDelta);
        Vec3d direction = player.getRotationVec(tickDelta);
        double reach = player.getEntityInteractionRange();
        HitResult vanillaHit = client.crosshairTarget;
        double nearest = vanillaHit != null && vanillaHit.getType() != HitResult.Type.MISS
            ? Math.min(reach, eye.distanceTo(vanillaHit.getPos())) : reach;
        AbstractClientPlayerEntity holder = null;
        Vec3d hit = null;
        for (AbstractClientPlayerEntity candidate : client.world.getPlayers()) {
            if (candidate == player || !ServingTray.isCarrying(candidate)
                || !client.world.getWorldBorder().contains(candidate.getBlockPos())) continue;
            Vec3d origin = candidate.getLerpedPos(tickDelta);
            double scale = candidate.getScale();
            if (origin.squaredDistanceTo(eye) > (reach + 2 * scale) * (reach + 2 * scale)) continue;
            float yaw = MathHelper.lerpAngleDegrees(tickDelta, candidate.prevBodyYaw, candidate.bodyYaw);
            float inverseYaw = (yaw - 180) * MathHelper.RADIANS_PER_DEGREE;
            Vec3d start = eye.subtract(origin).rotateY(inverseYaw).multiply(1 / scale);
            Vec3d end = start.add(direction.rotateY(inverseYaw).multiply(nearest / scale));
            boolean sneaking = candidate.isInSneakingPose();
            double y = sneaking ? TrayPlacement.SNEAK_HEIGHT : TrayPlacement.STAND_HEIGHT;
            double z = TrayPlacement.CENTER_Z * TrayPlacement.PLAYER_RENDER_SCALE;
            Box tray = new Box(-0.45, y - 0.085, z - 0.26, 0.45, y + 0.14, z + 0.26);
            var localHit = tray.raycast(start, end);
            if (localHit.isPresent()) {
                nearest = start.distanceTo(localHit.get()) * scale;
                holder = candidate;
                hit = eye.add(direction.multiply(nearest));
            }
        }
        if (holder != null) {
            ClientPlayNetworking.send(new TrayPlacement.Take(holder.getId(), hit));
            ci.cancel();
        }
    }
}
