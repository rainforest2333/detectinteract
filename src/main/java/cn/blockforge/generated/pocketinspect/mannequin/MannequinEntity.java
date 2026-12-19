package cn.blockforge.generated.pocketinspect.mannequin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public final class MannequinEntity extends Entity {
    private static final TrackedData<NbtCompound> SKIN = DataTracker.registerData(
        MannequinEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);

    private boolean cuffsVisible;

    public MannequinEntity(EntityType<? extends MannequinEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(SKIN, new NbtCompound());
    }

    public NbtCompound skin() {
        return dataTracker.get(SKIN);
    }

    void setSkin(NbtCompound skin) {
        dataTracker.set(SKIN, skin);
    }

    @Override protected void readCustomDataFromNbt(NbtCompound nbt) {
        setSkin(nbt.getCompound("MannequinSkin"));
    }

    @Override protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.put("MannequinSkin", skin());
    }

    @Override public boolean canHit() {
        return !isRemoved();
    }

    @Override public boolean isCollidable() {
        return !isRemoved();
    }

    public boolean cuffsVisible() {
        return cuffsVisible;
    }

    public void setCuffsVisible(boolean visible) {
        if (getWorld().isClient) cuffsVisible = visible;
    }

    @Override public ActionResult interact(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND || player.isSpectator()) return ActionResult.PASS;
        if (player instanceof ServerPlayerEntity serverPlayer) {
            boolean holdingCuffs = player.getMainHandStack().isOf(MannequinRegistry.HANDCUFFS)
                || player.getOffHandStack().isOf(MannequinRegistry.HANDCUFFS);
            if (!MannequinHandcuffs.interact(serverPlayer, this, holdingCuffs)) {
                MannequinRegistry.open(serverPlayer, this);
            }
        }
        return ActionResult.CONSUME;
    }

    @Override public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient || isRemoved() || !(source.getAttacker() instanceof ServerPlayerEntity player)
            || source.getSource() != player || player.isSpectator() || !player.canInteractWithEntity(this, 0.0)) {
            return false;
        }
        if (!player.isSneaking()) return false;
        if (MannequinHandcuffs.isActive(player.getServerWorld(), this)) return false;
        if (!player.isCreative()) dropItem(MannequinRegistry.ITEM);
        discard();
        return true;
    }
}
