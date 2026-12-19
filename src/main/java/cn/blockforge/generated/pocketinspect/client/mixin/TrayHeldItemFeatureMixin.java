package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import cn.blockforge.generated.pocketinspect.tray.TrayPlacement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemFeatureRenderer.class)
public abstract class TrayHeldItemFeatureMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V",
        at = @At("HEAD"), cancellable = true)
    private void pocketInspect$renderTray(MatrixStack matrices, VertexConsumerProvider vertices, int light,
            LivingEntity entity, float limbAngle, float limbDistance, float tickDelta, float age, float yaw, float pitch,
            CallbackInfo ci) {
        if (!ServingTray.isCarrying(entity)) return;
        matrices.push();
        matrices.translate(0, entity.isInSneakingPose() ? TrayPlacement.SNEAK_Y : TrayPlacement.STAND_Y, TrayPlacement.CENTER_Z);
        // Item models are Y-up, while the player's model is Y-down.
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
        MinecraftClient.getInstance().getItemRenderer().renderItem(entity, entity.getMainHandStack(),
            ModelTransformationMode.NONE, false, matrices, vertices, entity.getWorld(), light,
            OverlayTexture.DEFAULT_UV, entity.getId());
        matrices.pop();
        ci.cancel();
    }
}
