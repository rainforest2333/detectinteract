package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntityModel.class)
public abstract class TrayPlayerModelMixin<T extends LivingEntity> extends BipedEntityModel<T> {
    protected TrayPlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "getTexturedModelData", at = @At("RETURN"))
    private static void pocketInspect$addBentArms(Dilation dilation, boolean thin,
            CallbackInfoReturnable<ModelData> cir) {
        ModelPartData root = cir.getReturnValue().getRoot();
        int width = thin ? 3 : 4;
        pocketInspect$addBentArm(root.getChild("right_arm"), 1 - width, width, 40, 16, dilation);
        pocketInspect$addBentArm(root.getChild("left_arm"), -1, width, 32, 48, dilation);
        pocketInspect$addBentArm(root.getChild("right_sleeve"), 1 - width, width, 40, 32, dilation.add(0.25f));
        pocketInspect$addBentArm(root.getChild("left_sleeve"), -1, width, 48, 48, dilation.add(0.25f));
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void pocketInspect$hideBentArmsByDefault(ModelPart root, boolean thin, CallbackInfo ci) {
        // 人物摆件直接渲染模型，不调用 setAngles，弯曲手臂必须在构造时就隐藏。
        PlayerEntityModel<?> model = (PlayerEntityModel<?>) (Object) this;
        pocketInspect$setBentVisible(rightArm, false);
        pocketInspect$setBentVisible(leftArm, false);
        pocketInspect$setBentVisible(model.rightSleeve, false);
        pocketInspect$setBentVisible(model.leftSleeve, false);
    }

    @Unique
    private static void pocketInspect$addBentArm(ModelPartData arm, int x, int width, int u, int v, Dilation dilation) {
        ModelPartData upper = arm.addChild("pocket_inspect_bent", ModelPartBuilder.create()
            .uv(u, v).cuboid(x, -2, -2, width, 8, 4, dilation), ModelTransform.NONE);
        upper.addChild("forearm", ModelPartBuilder.create()
            .uv(u, v + 6).cuboid(x, -2, -2, width, 6, 4, dilation.add(0.01f)),
            ModelTransform.of(0, 4.5f, 0, -1.43f, 0, 0));
    }

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void pocketInspect$poseTrayArms(T entity, float limbAngle, float limbDistance, float age,
            float headYaw, float headPitch, CallbackInfo ci) {
        PlayerEntityModel<?> model = (PlayerEntityModel<?>) (Object) this;
        boolean carrying = ServingTray.isCarrying(entity);
        boolean sneak = entity.isInSneakingPose();
        pocketInspect$setBent(rightArm, carrying, -5, sneak);
        pocketInspect$setBent(leftArm, carrying, 5, sneak);
        pocketInspect$setBent(model.rightSleeve, carrying, -5, sneak);
        pocketInspect$setBent(model.leftSleeve, carrying, 5, sneak);
    }

    @Unique
    private static void pocketInspect$setBentVisible(ModelPart arm, boolean visible) {
        if (arm.hasChild("pocket_inspect_bent")) {
            arm.getChild("pocket_inspect_bent").visible = visible;
        }
    }

    @Unique
    private static void pocketInspect$setBent(ModelPart arm, boolean carrying, int x, boolean sneak) {
        if (!arm.hasChild("pocket_inspect_bent")) return;
        arm.hidden = carrying;
        pocketInspect$setBentVisible(arm, carrying);
        if (carrying) {
            arm.setPivot(x, (sneak ? 3.2f : 0) + arm.getDefaultTransform().pivotY, 0);
            arm.setAngles(-0.23f, 0, 0);
        }
    }
}
