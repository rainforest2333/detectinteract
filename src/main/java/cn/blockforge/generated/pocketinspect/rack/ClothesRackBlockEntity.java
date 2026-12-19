package cn.blockforge.generated.pocketinspect.rack;

import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

public final class ClothesRackBlockEntity extends BlockEntity {
    static final int CAPACITY = 3;
    private final ItemStack[] cuffs = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

    ClothesRackBlockEntity(BlockPos pos, BlockState state) {
        super(ClothesRackRegistry.BLOCK_ENTITY, pos, state);
    }

    int occupiedSlots() {
        int mask = 0;
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (!cuffs[slot].isEmpty()) mask |= 1 << slot;
        }
        return mask;
    }

    void hang(int slot, ItemStack stack) {
        cuffs[slot] = stack;
        markDirty();
    }

    ItemStack take(int slot) {
        ItemStack stack = cuffs[slot];
        cuffs[slot] = ItemStack.EMPTY;
        markDirty();
        return stack;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (!cuffs[slot].isEmpty()) nbt.put("Cuff" + slot, cuffs[slot].encode(registries));
        }
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        for (int slot = 0; slot < CAPACITY; slot++) {
            cuffs[slot] = readCuff(nbt, registries, "Cuff" + slot);
        }
        if (occupiedSlots() == 0) cuffs[1] = readCuff(nbt, registries, "Cuffs");
    }

    private static ItemStack readCuff(NbtCompound nbt, RegistryWrapper.WrapperLookup registries, String key) {
        ItemStack stored = ItemStack.fromNbtOrEmpty(registries, nbt.getCompound(key));
        return stored.isOf(MannequinRegistry.HANDCUFFS) ? stored.copyWithCount(1) : ItemStack.EMPTY;
    }

    @Override
    public boolean copyItemDataRequiresOperator() {
        return true;
    }
}
