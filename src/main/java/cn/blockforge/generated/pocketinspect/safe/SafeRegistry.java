package cn.blockforge.generated.pocketinspect.safe;

import java.util.Map;
import java.util.WeakHashMap;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

public final class SafeRegistry {
    public static final int MIN_PIN_LENGTH = 4;
    public static final int MAX_PIN_LENGTH = 8;
    public static final int INVENTORY_SIZE = 27;

    private static final Map<ServerPlayerEntity, Long> RETRY_AFTER = new WeakHashMap<>();
    private static final Identifier SAFE_ID = Identifier.of(DimdMod.MOD_ID, "password_safe");

    public static final PasswordSafeBlock BLOCK = Registry.register(Registries.BLOCK, SAFE_ID,
        new PasswordSafeBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY)
            .strength(4.0F, 1200.0F).sounds(BlockSoundGroup.METAL).nonOpaque().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item ITEM = Registry.register(Registries.ITEM, SAFE_ID, new BlockItem(BLOCK, new Item.Settings()));
    public static final BlockEntityType<PasswordSafeBlockEntity> BLOCK_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, SAFE_ID, FabricBlockEntityTypeBuilder.create(PasswordSafeBlockEntity::new, BLOCK).build());
    public static final ExtendedScreenHandlerType<SafePinHandler, Boolean> PIN_HANDLER = Registry.register(
        Registries.SCREEN_HANDLER, Identifier.of(DimdMod.MOD_ID, "safe_pin"),
        new ExtendedScreenHandlerType<>(SafePinHandler::new, PacketCodecs.BOOL));
    public static final ScreenHandlerType<GenericContainerScreenHandler> CONTENTS_HANDLER = Registry.register(
        Registries.SCREEN_HANDLER, Identifier.of(DimdMod.MOD_ID, "safe_contents"),
        new ScreenHandlerType<>(SafeRegistry::createClientContents, FeatureFlags.VANILLA_FEATURES));

    private static GenericContainerScreenHandler createClientContents(int syncId, PlayerInventory playerInventory) {
        return new GenericContainerScreenHandler(CONTENTS_HANDLER, syncId, playerInventory, new SimpleInventory(INVENTORY_SIZE), 3);
    }

    private SafeRegistry() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(SubmitSafePinPayload.ID, SubmitSafePinPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SubmitSafePinPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                if (player.currentScreenHandler instanceof SafePinHandler handler && handler.syncId == payload.syncId()) {
                    handler.submit(player, payload.pin());
                }
            });
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
            if (state.isOf(BLOCK) && !player.isCreative()
                && (!(entity instanceof PasswordSafeBlockEntity safe) || !safe.isOwner(player))) {
                player.sendMessage(Text.translatable("message.pocket_inspect.safe_break_denied"), true);
                return false;
            }
            return true;
        });
    }

    static boolean isValidPin(String pin) {
        if (pin.length() < MIN_PIN_LENGTH || pin.length() > MAX_PIN_LENGTH) {
            return false;
        }
        return pin.chars().allMatch(digit -> digit >= '0' && digit <= '9');
    }

    static boolean isCoolingDown(ServerPlayerEntity player) {
        return RETRY_AFTER.getOrDefault(player, 0L) > Util.getMeasuringTimeMs();
    }

    static void delayRetry(ServerPlayerEntity player) {
        RETRY_AFTER.put(player, Util.getMeasuringTimeMs() + 1500L);
    }
}
