package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.SearchClosePayload;
import cn.blockforge.generated.pocketinspect.SearchOpenPayload;
import cn.blockforge.generated.pocketinspect.cage.IronCageRegistry;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.Download;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.State;
import cn.blockforge.generated.pocketinspect.computer.ComputerRegistry;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinEntity;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.Cuffs;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.Open;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.Result;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import cn.blockforge.generated.pocketinspect.safe.SafeRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.RenderLayer;

public class DimdClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // 原版铁栏杆使用 CutoutMipped。直接注册可避免在 Iris 初始化前查询方块渲染层。
        BlockRenderLayerMap.INSTANCE.putBlock(IronCageRegistry.BLOCK, RenderLayer.getCutoutMipped());
        HandledScreens.register(DimdMod.POCKET_SCREEN_HANDLER, PocketScreen::new);
        HandledScreens.register(SafeRegistry.PIN_HANDLER, SafePinScreen::new);
        HandledScreens.register(SafeRegistry.CONTENTS_HANDLER, SafeContentsScreen::new);
        HandledScreens.register(ComputerRegistry.SCREEN, ComputerScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(State.ID, (payload, context) -> {
            if (context.client().currentScreen instanceof ComputerScreen screen) screen.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(Download.ID, (payload, context) -> {
            if (context.client().currentScreen instanceof ComputerScreen screen) screen.receive(payload);
        });

        ClientPlayNetworking.registerGlobalReceiver(SearchOpenPayload.ID, (payload, context) ->
            context.client().execute(() ->
                context.client().setScreen(new PocketSelectScreen(payload.owner(), payload.ownerName()))
            )
        );

        ClientPlayNetworking.registerGlobalReceiver(SearchClosePayload.ID, (payload, context) ->
            context.client().execute(() -> {
                if (context.client().currentScreen instanceof PocketSelectScreen screen && screen.isSearch()) {
                    screen.close();
                }
            })
        );

        EntityRendererRegistry.register(MannequinRegistry.TYPE, MannequinRenderer::new);
        MannequinTextures.register();
        ClientPlayNetworking.registerGlobalReceiver(Cuffs.ID, (payload, context) -> {
            var world = context.client().world;
            if (world != null && world.getEntityById(payload.entityId()) instanceof MannequinEntity mannequin
                && mannequin.getUuid().equals(payload.entityUuid())) {
                mannequin.setCuffsVisible(payload.active());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Open.ID, (payload, context) ->
            context.client().setScreen(new MannequinScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(Result.ID, (payload, context) -> {
            if (context.client().currentScreen instanceof MannequinScreen screen) screen.receive(payload);
        });
        IdentityLabels.register();
        IdentityScreen.register();

        FloorPlanKeys.register();
        RecorderClient.register();
        InventoryPocketButtons.register();
        ModelPredicateProviderRegistry.register(ServingTray.ITEM, Identifier.of(DimdMod.MOD_ID, "tray_fill"),
            (stack, world, entity, seed) -> ServingTray.count(stack) / (float) ServingTray.CAPACITY);
    }
}
