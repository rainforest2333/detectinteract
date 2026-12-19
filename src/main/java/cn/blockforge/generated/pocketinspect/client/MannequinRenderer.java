package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.*;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinEntity;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

final class MannequinRenderer extends EntityRenderer<MannequinEntity> {
    private static final Identifier STEVE_WIDE = Identifier.ofVanilla("textures/entity/player/wide/steve.png");
    private static final Identifier STEVE_SLIM = Identifier.ofVanilla("textures/entity/player/slim/steve.png");
    private final Map<MannequinEntity, Appearance> appearances = new WeakHashMap<>();
    private final PlayerEntityModel<LivingEntity> wide;
    private final PlayerEntityModel<LivingEntity> slim;
    private final ItemStack cuffs = new ItemStack(MannequinRegistry.HANDCUFFS);

    MannequinRenderer(EntityRendererFactory.Context context) {
        super(context);
        wide = new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER), false);
        slim = new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER_SLIM), true);
        wide.child = false;
        slim.child = false;
        shadowRadius = 0.35F;
    }

    @Override public void render(MannequinEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                                 VertexConsumerProvider vertices, int light) {
        Appearance appearance = appearance(entity);
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - yaw));
        matrices.scale(-0.9375F, -0.9375F, 0.9375F);
        matrices.translate(0.0F, -1.5F, 0.0F);
        boolean slimArms = appearance.slimArms();
        var model = slimArms ? slim : wide;
        boolean cuffed = entity.cuffsVisible();
        float pitch = cuffed ? -(float) Math.PI / 2.0F : 0.0F;
        model.leftArm.pitch = pitch;
        model.rightArm.pitch = pitch;
        model.leftSleeve.copyTransform(model.leftArm);
        model.rightSleeve.copyTransform(model.rightArm);
        model.render(matrices, vertices.getBuffer(RenderLayer.getEntityTranslucent(appearance.texture(entity))),
            light, OverlayTexture.DEFAULT_UV, -1);
        if (cuffed) {
            matrices.push();
            matrices.translate(0.0F, model.rightArm.pivotY / 16.0F, -8.5F / 16.0F);
            if (slimArms) matrices.scale(11.0F / 12.0F, 1.0F, 1.0F);
            MinecraftClient.getInstance().getItemRenderer().renderItem(cuffs, ModelTransformationMode.NONE,
                light, OverlayTexture.DEFAULT_UV, matrices, vertices, entity.getWorld(), entity.getId());
            matrices.pop();
        }
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertices, light);
    }

    @Override public Identifier getTexture(MannequinEntity entity) {
        return appearance(entity).texture(entity);
    }

    private Appearance appearance(MannequinEntity entity) {
        NbtCompound skin = entity.skin();
        Appearance appearance = appearances.get(entity);
        if (appearance != null && appearance.skin == skin) return appearance;
        var client = MinecraftClient.getInstance();
        byte[] localPixels = null;
        CompletableFuture<SkinTextures> accountTexture = null;
        if (skin.getInt("Source") == LOCAL) {
            localPixels = skin.getByteArray("Pixels");
        } else if (skin.getInt("Source") == ACCOUNT && skin.contains("Profile")) {
            var profile = ProfileComponent.CODEC.parse(NbtOps.INSTANCE, skin.get("Profile")).result();
            if (profile.isPresent()) {
                accountTexture = client.getSkinProvider().fetchSkinTextures(profile.get().gameProfile())
                    .exceptionally(error -> null);
            }
        }
        appearance = new Appearance(skin, localPixels, accountTexture);
        appearances.put(entity, appearance);
        return appearance;
    }

    private record Appearance(NbtCompound skin, byte[] local, CompletableFuture<SkinTextures> account) {
        private SkinTextures accountSkin() {
            return account == null ? null : account.getNow(null);
        }

        boolean slimArms() {
            int arms = skin.getInt("Arms");
            var downloaded = accountSkin();
            return arms == SLIM || (arms == AUTO && downloaded != null && downloaded.model() == SkinTextures.Model.SLIM);
        }

        Identifier texture(MannequinEntity entity) {
            if (local != null) {
                Identifier texture = MannequinTextures.get(entity.getUuid(), local);
                if (texture != null) return texture;
            }
            var downloaded = accountSkin();
            if (downloaded != null) return downloaded.texture();
            return slimArms() ? STEVE_SLIM : STEVE_WIDE;
        }
    }
}
