package cn.blockforge.generated.pocketinspect;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class SearchCommand {
    private SearchCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
    }

    private static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("search")
            .then(CommandManager.literal("allow").executes(context -> set(context, true)))
            .then(CommandManager.literal("close").executes(context -> set(context, false)))
            .then(CommandManager.literal("status").executes(SearchCommand::status)));
    }

    private static boolean canToggle(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        return source.hasPermissionLevel(2) || (player != null && source.getServer().isHost(player.getGameProfile()));
    }

    private static int set(CommandContext<ServerCommandSource> context, boolean enabled) {
        ServerCommandSource source = context.getSource();
        MinecraftServer server = source.getServer();
        if (!canToggle(source)) {
            source.sendError(Text.translatable("command.pocket_inspect.no_permission"));
            return 0;
        }

        PocketStore store = PocketStore.get(server);
        if (store.isSearchEnabled() == enabled) {
            return status(context);
        }
        store.setSearchEnabled(enabled);
        if (!enabled) {
            DimdMod.closeSearches(server);
        }
        Text feedback = enabled
            ? Text.translatableWithFallback("command.pocket_inspect.allowed", "Server-wide pocket search is now enabled.")
            : Text.translatableWithFallback("command.pocket_inspect.closed", "Server-wide pocket search is now disabled.");
        server.getPlayerManager().broadcast(feedback, false);
        if (source.getPlayer() == null) {
            source.sendFeedback(() -> feedback, false);
        }
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        boolean enabled = PocketStore.get(source.getServer()).isSearchEnabled();
        Text feedback = enabled
            ? Text.translatableWithFallback("command.pocket_inspect.status_on", "Server-wide pocket search is enabled.")
            : Text.translatableWithFallback("command.pocket_inspect.status_off", "Server-wide pocket search is disabled.");
        source.sendFeedback(() -> feedback, false);
        return enabled ? 1 : 0;
    }
}
