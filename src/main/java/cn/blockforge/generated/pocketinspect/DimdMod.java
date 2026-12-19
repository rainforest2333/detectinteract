package cn.blockforge.generated.pocketinspect;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.cage.IronCageRegistry;
import cn.blockforge.generated.pocketinspect.computer.ComputerRegistry;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanServer;
import cn.blockforge.generated.pocketinspect.identity.IdentityAdmin;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import cn.blockforge.generated.pocketinspect.rack.ClothesRackRegistry;
import cn.blockforge.generated.pocketinspect.recorder.VoiceRecorder;
import cn.blockforge.generated.pocketinspect.safe.SafeRegistry;
import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;

public final class DimdMod implements ModInitializer {
    public static final String MOD_ID = "pocket_inspect";
    public static final Logger LOGGER = LoggerFactory.getLogger("DetectInteract");

    private static final Map<UUID, UUID> PENDING_SEARCHES = new HashMap<>();

    public static final ScreenHandlerType<PocketScreenHandler> POCKET_SCREEN_HANDLER = Registry.register(
        Registries.SCREEN_HANDLER,
        Identifier.of(MOD_ID, "pocket"),
        new ExtendedScreenHandlerType<>(PocketScreenHandler::new, PocketOpenData.CODEC)
    );

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(SelectPocketPayload.ID, SelectPocketPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SearchOpenPayload.ID, SearchOpenPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SearchClosePayload.ID, SearchClosePayload.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID playerId = handler.player.getUuid();
            PENDING_SEARCHES.remove(playerId);
            PENDING_SEARCHES.values().removeIf(playerId::equals);
        });
        ServerPlayNetworking.registerGlobalReceiver(SelectPocketPayload.ID, (payload, context) -> {
            MinecraftServer server = context.server();
            ServerPlayerEntity player = context.player();
            server.execute(() -> handleSelectPocket(server, player, payload));
        });

        UseEntityCallback.EVENT.register(DimdMod::onUseEntity);
        SearchCommand.register();
        SafeRegistry.register();
        VoiceRecorder.register();
        MannequinRegistry.register();
        IdentityAdmin.register();
        ClothesRackRegistry.register();
        IronCageRegistry.register();
        ComputerRegistry.register();
        FloorPlanServer.register();
        ServingTray.register();
        ModItemGroups.register();
    }

    private static void handleSelectPocket(MinecraftServer server, ServerPlayerEntity player, SelectPocketPayload payload) {
        UUID owner = payload.owner();
        int index = payload.index();
        if (index < 0 || index >= PocketType.count() || !player.isAlive() || player.isSpectator()) {
            return;
        }

        boolean self = player.getUuid().equals(owner);
        PocketStore store = PocketStore.get(server);
        ServerPlayerEntity target = player;
        if (!self) {
            if (!store.isSearchEnabled()) {
                player.sendMessage(Text.translatable("message.pocket_inspect.search_off"), true);
                return;
            }
            if (!PENDING_SEARCHES.remove(player.getUuid(), owner)) {
                player.sendMessage(Text.translatable("message.pocket_inspect.search_unavailable"), true);
                return;
            }
            target = server.getPlayerManager().getPlayer(owner);
            if (target == null) {
                player.sendMessage(Text.translatable("message.pocket_inspect.offline"), true);
                return;
            }
            if (!isInSearchRange(player, target)) {
                player.sendMessage(Text.translatable("message.pocket_inspect.search_unavailable"), true);
                return;
            }
        }

        PocketType type = PocketType.byIndex(index);
        PocketOpenData data = new PocketOpenData(owner, index, self);
        Text title = self
            ? type.getText()
            : Text.translatable("gui.pocket_inspect.search_title", target.getDisplayName(), type.getText());
        SimpleInventory inventory = store.pockets(owner).pocket(index);

        player.openHandledScreen(new ExtendedScreenHandlerFactory<PocketOpenData>() {
            @Override
            public PocketOpenData getScreenOpeningData(ServerPlayerEntity openingPlayer) {
                return data;
            }

            @Override
            public Text getDisplayName() {
                return title;
            }

            @Override
            public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity menuPlayer) {
                return PocketScreenHandler.createServer(syncId, playerInventory, data, inventory);
            }
        });
    }

    private static ActionResult onUseEntity(PlayerEntity player, World world, Hand hand, Entity entity, EntityHitResult hitResult) {
        if (hand != Hand.MAIN_HAND || !(world instanceof ServerWorld) || player.getStackInHand(hand).isOf(VoiceRecorder.ITEM)) {
            return ActionResult.PASS;
        }
        if (!(player instanceof ServerPlayerEntity searcher) || !(entity instanceof ServerPlayerEntity target)) {
            return ActionResult.PASS;
        }
        if (searcher == target || !isInSearchRange(searcher, target)) {
            return ActionResult.PASS;
        }

        MinecraftServer server = searcher.getServer();
        if (server == null || !ServerPlayNetworking.canSend(searcher, SearchOpenPayload.ID)) {
            return ActionResult.PASS;
        }
        if (!PocketStore.get(server).isSearchEnabled()) {
            searcher.sendMessage(Text.translatable("message.pocket_inspect.search_off"), true);
            return ActionResult.PASS;
        }

        PENDING_SEARCHES.put(searcher.getUuid(), target.getUuid());
        ServerPlayNetworking.send(searcher, new SearchOpenPayload(target.getUuid(), target.getGameProfile().getName()));
        return ActionResult.SUCCESS;
    }

    static boolean isInSearchRange(ServerPlayerEntity searcher, ServerPlayerEntity target) {
        return searcher.isAlive() && !searcher.isSpectator() && target.isAlive()
            && searcher.getWorld() == target.getWorld() && searcher.canInteractWithEntity(target, 0.0);
    }

    static void closeSearches(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            PENDING_SEARCHES.remove(player.getUuid());
            if (ServerPlayNetworking.canSend(player, SearchClosePayload.ID)) {
                ServerPlayNetworking.send(player, SearchClosePayload.INSTANCE);
            }
            if (player.currentScreenHandler instanceof PocketScreenHandler handler && !handler.canDeposit()) {
                player.closeHandledScreen();
            }
        }
    }
}
