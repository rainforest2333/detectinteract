package cn.blockforge.generated.pocketinspect;

import java.util.UUID;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;

public class PocketScreenHandler extends ScreenHandler {
    public static final int POCKET_COLUMNS = 4;
    public static final int POCKET_ROWS = PocketStore.POCKET_SIZE / POCKET_COLUMNS;

    public static final int POCKET_X = 53;
    public static final int POCKET_Y = 18;
    public static final int PLAYER_INV_Y = 67;
    public static final int HOTBAR_Y = 125;

    private final Inventory pocketInventory;
    private final UUID owner;
    private final int pocketIndex;
    private final boolean canDeposit;

    public PocketScreenHandler(int syncId, PlayerInventory playerInventory, PocketOpenData data) {
        this(syncId, playerInventory, data, new SimpleInventory(PocketStore.POCKET_SIZE));
    }

    public static PocketScreenHandler createServer(int syncId, PlayerInventory playerInventory, PocketOpenData data, Inventory pocketInventory) {
        return new PocketScreenHandler(syncId, playerInventory, data, pocketInventory);
    }

    private PocketScreenHandler(int syncId, PlayerInventory playerInventory, PocketOpenData data, Inventory pocketInventory) {
        super(DimdMod.POCKET_SCREEN_HANDLER, syncId);
        checkSize(pocketInventory, PocketStore.POCKET_SIZE);
        this.pocketInventory = pocketInventory;
        this.owner = data.owner();
        this.pocketIndex = data.index();
        this.canDeposit = data.canDeposit();

        for (int index = 0; index < PocketStore.POCKET_SIZE; index++) {
            int column = index % POCKET_COLUMNS;
            int row = index / POCKET_COLUMNS;
            this.addSlot(new PocketSlot(pocketInventory, index, POCKET_X + column * 18, POCKET_Y + row * 18));
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, 9 + row * 9 + column, 8 + column * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, HOTBAR_Y));
        }
    }

    public static int pocketSlotX(int column) {
        return POCKET_X + column * 18;
    }

    public static int pocketSlotY(int row) {
        return POCKET_Y + row * 18;
    }

    public UUID getOwner() {
        return this.owner;
    }

    public int getPocketIndex() {
        return this.pocketIndex;
    }

    public boolean canDeposit() {
        return this.canDeposit;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        if (this.canDeposit || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return true;
        }
        var server = serverPlayer.getServer();
        if (server == null || !PocketStore.get(server).isSearchEnabled()) {
            return false;
        }
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(this.owner);
        return target != null && DimdMod.isInSearchRange(serverPlayer, target);
    }

    @Override
    public boolean canInsertIntoSlot(ItemStack stack, Slot slot) {
        if (this.isPocketSlot(slot)) {
            return this.canDeposit;
        }
        return super.canInsertIntoSlot(stack, slot);
    }

    private boolean isPocketSlot(Slot slot) {
        return slot.inventory == this.pocketInventory;
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasStack()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getStack();
        result = stack.copy();

        if (index < PocketStore.POCKET_SIZE) {
            if (!this.insertItem(stack, PocketStore.POCKET_SIZE, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!this.canDeposit || !this.insertItem(stack, 0, PocketStore.POCKET_SIZE, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setStack(ItemStack.EMPTY);
        } else {
            slot.markDirty();
        }
        return result;
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        this.pocketInventory.onClose(player);
    }

    private final class PocketSlot extends Slot {
        private PocketSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return PocketScreenHandler.this.canDeposit;
        }
    }
}
