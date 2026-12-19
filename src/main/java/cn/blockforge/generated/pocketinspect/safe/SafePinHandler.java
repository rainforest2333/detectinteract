package cn.blockforge.generated.pocketinspect.safe;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;

public final class SafePinHandler extends ScreenHandler {
    public static final int INVALID_PIN = 1;
    public static final int WRONG_PIN = 2;
    public static final int RETRY_LATER = 3;

    private final boolean setup;
    private final PasswordSafeBlockEntity safe;
    private final Property status = addProperty(Property.create());

    public SafePinHandler(int syncId, PlayerInventory inventory, Boolean setup) {
        this(syncId, setup, null);
    }

    SafePinHandler(int syncId, boolean setup, PasswordSafeBlockEntity safe) {
        super(SafeRegistry.PIN_HANDLER, syncId);
        this.setup = setup;
        this.safe = safe;
    }

    public boolean isSetup() {
        return setup;
    }

    public int status() {
        return status.get();
    }

    void submit(ServerPlayerEntity player, String pin) {
        if (safe == null || !canUse(player)) {
            player.closeHandledScreen();
            return;
        }
        if (!SafeRegistry.isValidPin(pin)) {
            status.set(INVALID_PIN);
            return;
        }
        if (setup) {
            if (safe.configure(player, pin)) {
                player.closeHandledScreen();
                player.sendMessage(net.minecraft.text.Text.translatable("message.pocket_inspect.safe_configured"), true);
            }
            return;
        }
        if (SafeRegistry.isCoolingDown(player)) {
            status.set(RETRY_LATER);
            return;
        }
        if (safe.matchesPin(pin)) {
            safe.openContents(player);
        } else {
            SafeRegistry.delayRetry(player);
            status.set(WRONG_PIN);
        }
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return safe == null || (safe.canAccess(player) && (setup
            ? !safe.isConfigured() && safe.isOwner(player)
            : safe.isConfigured()));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }
}
