package cn.blockforge.generated.pocketinspect.safe;

import java.util.UUID;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class PasswordSafeBlockEntity extends BlockEntity {
    private static final String NAME = "block.pocket_inspect.password_safe";
    private final SimpleInventory inventory = new SimpleInventory(SafeRegistry.INVENTORY_SIZE) {
        @Override
        public boolean canPlayerUse(PlayerEntity player) {
            return isConfigured() && canAccess(player);
        }
    };
    private UUID owner;
    private String pin = "";

    public PasswordSafeBlockEntity(BlockPos pos, BlockState state) {
        super(SafeRegistry.BLOCK_ENTITY, pos, state);
        inventory.addListener(inv -> markDirty());
    }

    SimpleInventory inventory() {
        return inventory;
    }

    boolean isConfigured() {
        return !pin.isEmpty();
    }

    boolean isOwner(PlayerEntity player) {
        return player.getUuid().equals(owner);
    }

    void claimIfUnowned(ServerPlayerEntity player) {
        if (owner == null && !isConfigured()) {
            owner = player.getUuid();
            markDirty();
        }
    }

    boolean configure(ServerPlayerEntity player, String newPin) {
        if (isConfigured() || !isOwner(player) || !SafeRegistry.isValidPin(newPin)) {
            return false;
        }
        pin = newPin;
        markDirty();
        return true;
    }

    boolean matchesPin(String candidate) {
        return isConfigured() && pin.equals(candidate);
    }

    boolean canAccess(PlayerEntity player) {
        return world != null && player.getWorld() == world && player.isAlive() && !player.isSpectator()
            && !isRemoved() && player.canInteractWithBlockAt(pos, 0.0) && world.getBlockEntity(pos) == this;
    }

    void openKeypad(ServerPlayerEntity player) {
        boolean setup = !isConfigured();
        if (!canAccess(player) || (setup && !isOwner(player))) {
            return;
        }
        player.openHandledScreen(new ExtendedScreenHandlerFactory<Boolean>() {
            @Override
            public Boolean getScreenOpeningData(ServerPlayerEntity openingPlayer) {
                return setup;
            }

            @Override
            public Text getDisplayName() {
                return Text.translatable(setup ? "gui.pocket_inspect.safe_setup" : "gui.pocket_inspect.safe_unlock");
            }

            @Override
            public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity menuPlayer) {
                return new SafePinHandler(syncId, setup, PasswordSafeBlockEntity.this);
            }
        });
    }

    void openContents(ServerPlayerEntity player) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, menuPlayer) ->
            new GenericContainerScreenHandler(SafeRegistry.CONTENTS_HANDLER, syncId, playerInventory, inventory, 3),
            Text.translatable(NAME)));
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        if (owner != null) {
            nbt.putUuid("SafeOwner", owner);
        }
        if (isConfigured()) {
            nbt.putString("SafePin", pin);
        }
        Inventories.writeNbt(nbt, inventory.getHeldStacks(), registries);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        owner = nbt.containsUuid("SafeOwner") ? nbt.getUuid("SafeOwner") : null;
        pin = nbt.getString("SafePin");
        inventory.getHeldStacks().clear();
        Inventories.readNbt(nbt, inventory.getHeldStacks(), registries);
    }

    @Override
    public boolean copyItemDataRequiresOperator() {
        return true;
    }
}
