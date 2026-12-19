package cn.blockforge.generated.pocketinspect.computer;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Desktop;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.Command;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.Upload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ComputerRegistry {
    public static final ComputerBlock LAPTOP = block("laptop", true);
    public static final ComputerBlock DESKTOP = block("desktop_computer", false);
    public static final Item LAPTOP_ITEM = item("laptop", LAPTOP);
    public static final Item DESKTOP_ITEM = item("desktop_computer", DESKTOP);
    public static final BlockEntityType<ComputerBlockEntity> BLOCK_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE,
        id("computer"), FabricBlockEntityTypeBuilder.create(ComputerBlockEntity::new, LAPTOP, DESKTOP).build());
    public static final ExtendedScreenHandlerType<ComputerHandler, Desktop> SCREEN = Registry.register(Registries.SCREEN_HANDLER,
        id("computer"), new ExtendedScreenHandlerType<>(ComputerHandler::new, ComputerPackets.DESKTOP_CODEC));

    private ComputerRegistry() {}

    private static Identifier id(String path) { return Identifier.of(DimdMod.MOD_ID, path); }

    private static ComputerBlock block(String path, boolean portable) {
        return Registry.register(Registries.BLOCK, id(path), new ComputerBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.IRON_GRAY).strength(2.5F, 6.0F).sounds(BlockSoundGroup.METAL)
            .nonOpaque().pistonBehavior(PistonBehavior.BLOCK), portable));
    }

    private static Item item(String path, ComputerBlock block) {
        return Registry.register(Registries.ITEM, id(path), new BlockItem(block, new Item.Settings().maxCount(1)));
    }

    public static void register() {
        ComputerPackets.register();
        ServerPlayNetworking.registerGlobalReceiver(Command.ID, (payload, context) -> {
            var player = context.player();
            if (player.currentScreenHandler instanceof ComputerHandler handler && handler.syncId == payload.sync()) {
                handler.command(player, payload);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Upload.ID, (payload, context) -> {
            var player = context.player();
            if (player.currentScreenHandler instanceof ComputerHandler handler && handler.syncId == payload.sync()) {
                handler.upload(player, payload.chunk(), payload.batchEnd());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (player.currentScreenHandler instanceof ComputerHandler handler) handler.tick(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player.currentScreenHandler instanceof ComputerHandler computer) computer.stopTransfers();
        });
    }

    static void open(ServerPlayerEntity player, ComputerBlockEntity computer) {
        Desktop desktop = new Desktop(computer.hasPin(), computer.hasPin(), computer.hasPin() ? java.util.List.of() : computer.entries());
        player.openHandledScreen(new ExtendedScreenHandlerFactory<Desktop>() {
            @Override public Desktop getScreenOpeningData(ServerPlayerEntity openingPlayer) { return desktop; }
            @Override public Text getDisplayName() { return computer.getCachedState().getBlock().getName(); }
            @Override public ComputerHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity menuPlayer) {
                return new ComputerHandler(syncId, desktop, computer);
            }
        });
    }
}
