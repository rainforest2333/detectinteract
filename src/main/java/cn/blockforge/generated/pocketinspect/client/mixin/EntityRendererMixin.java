package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.client.IdentityLabels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity> {
    @Shadow protected abstract boolean hasLabel(T entity);

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderer;hasLabel(Lnet/minecraft/entity/Entity;)Z"))
    private boolean pocketInspect$showIdentity(EntityRenderer<T> renderer, T entity) {
        var viewer = MinecraftClient.getInstance().player;
        if (viewer != null && entity instanceof PlayerEntity && IdentityLabels.role(entity.getUuid()) != null
            && !entity.isInvisibleTo(viewer)) return true;
        return hasLabel(entity);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getDisplayName()Lnet/minecraft/text/Text;"))
    private Text pocketInspect$identityLabel(Entity entity) {
        if (entity instanceof PlayerEntity) {
            String role = IdentityLabels.role(entity.getUuid());
            float hue = (entity.getUuid().hashCode() >>> 8) / 16777216.0f;
            int color = MathHelper.hsvToRgb(hue, 0.55f, 1.0f);
            return (role == null ? entity.getDisplayName().copy() : Text.literal(role)).withColor(color);
        }
        return entity.getDisplayName();
    }
}
