package cn.blockforge.generated.pocketinspect;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

public final class PocketStore extends PersistentState {
    public static final int POCKET_SIZE = 8;

    private static final String PLAYERS_KEY = "players";
    private static final String SEARCH_KEY = "search_enabled";
    private static final String SAVED_DATA_ID = "pocket_inspect_pockets";

    private static final PersistentState.Type<PocketStore> TYPE = new PersistentState.Type<>(
        PocketStore::new, PocketStore::fromNbt, DataFixTypes.LEVEL
    );

    private final Map<UUID, PlayerPockets> players = new HashMap<>();
    private boolean searchEnabled;

    public static PocketStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, SAVED_DATA_ID);
    }

    public PlayerPockets pockets(UUID uuid) {
        return this.players.computeIfAbsent(uuid, key -> new PlayerPockets(this));
    }

    public boolean isSearchEnabled() {
        return this.searchEnabled;
    }

    public void setSearchEnabled(boolean enabled) {
        this.searchEnabled = enabled;
        this.markDirty();
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtCompound playersNbt = new NbtCompound();
        this.players.forEach((uuid, pockets) -> playersNbt.put(uuid.toString(), pockets.writeNbt(registries)));
        nbt.put(PLAYERS_KEY, playersNbt);
        nbt.putBoolean(SEARCH_KEY, this.searchEnabled);
        return nbt;
    }

    private static PocketStore fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        PocketStore store = new PocketStore();
        store.searchEnabled = nbt.getBoolean(SEARCH_KEY);
        NbtCompound playersNbt = nbt.getCompound(PLAYERS_KEY);
        for (String key : playersNbt.getKeys()) {
            try {
                UUID uuid = UUID.fromString(key);
                store.players.put(uuid, PlayerPockets.fromNbt(store, playersNbt.getCompound(key), registries));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return store;
    }

    public static final class PlayerPockets {
        private static final String POCKETS_KEY = "pockets";
        private static final String ITEMS_KEY = "items";

        private final PocketStore store;
        private final SimpleInventory[] pockets = new SimpleInventory[PocketType.count()];

        private PlayerPockets(PocketStore store) {
            this.store = store;
            for (int i = 0; i < this.pockets.length; i++) {
                SimpleInventory inventory = new SimpleInventory(POCKET_SIZE);
                inventory.addListener(changed -> this.store.markDirty());
                this.pockets[i] = inventory;
            }
        }

        public SimpleInventory pocket(int index) {
            return this.pockets[PocketType.byIndex(index).ordinal()];
        }

        public boolean isEmpty() {
            for (SimpleInventory pocket : this.pockets) {
                if (!pocket.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        private NbtCompound writeNbt(RegistryWrapper.WrapperLookup registries) {
            NbtCompound nbt = new NbtCompound();
            NbtList list = new NbtList();
            for (SimpleInventory pocket : this.pockets) {
                NbtCompound pocketNbt = new NbtCompound();
                pocketNbt.put(ITEMS_KEY, pocket.toNbtList(registries));
                list.add(pocketNbt);
            }
            nbt.put(POCKETS_KEY, list);
            return nbt;
        }

        private static PlayerPockets fromNbt(PocketStore store, NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            PlayerPockets pockets = new PlayerPockets(store);
            NbtList list = nbt.getList(POCKETS_KEY, NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < Math.min(list.size(), pockets.pockets.length); i++) {
                NbtList items = list.getCompound(i).getList(ITEMS_KEY, NbtElement.COMPOUND_TYPE);
                pockets.pockets[i].readNbtList(items, registries);
            }
            return pockets;
        }
    }
}
