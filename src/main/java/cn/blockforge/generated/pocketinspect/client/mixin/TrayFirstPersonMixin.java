package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class TrayFirstPersonMixin {
    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
        at = @At("HEAD"), cancellable = true)
    private void pocketInspect$renderTray(float tickDelta, MatrixStack matrices,
            VertexConsumerProvider.Immediate vertices, ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (!ServingTray.isCarrying(player)) return;
        matrices.push();
        matrices.translate(0, -0.44, -0.98);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(19));
        matrices.scale(0.89f, 0.89f, 0.89f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(player, player.getMainHandStack(),
            ModelTransformationMode.NONE, false, matrices, vertices, player.getWorld(), light,
            OverlayTexture.DEFAULT_UV, player.getId());
        matrices.pop();
        vertices.draw();
        ci.cancel();
    }
}
