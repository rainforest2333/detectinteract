package cn.blockforge.generated.pocketinspect.identity;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

public final class IdentityState extends PersistentState {
    private static final Type<IdentityState> TYPE = new Type<>(IdentityState::new, IdentityState::read, DataFixTypes.LEVEL);
    private static final Comparator<Identity> ORDER = Comparator.comparing(Identity::role, String.CASE_INSENSITIVE_ORDER)
        .thenComparing(Identity::account, String.CASE_INSENSITIVE_ORDER).thenComparing(Identity::player);

    private final Map<UUID, Identity> identities = new HashMap<>();
    private final Map<UUID, UUID> mannequinsByPlayer = new HashMap<>();
    private final Map<UUID, UUID> playersByMannequin = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> votes = new HashMap<>();
    private long voteRound;

    public static IdentityState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "pocket_inspect_identities");
    }

    public Identity identity(UUID player) {
        return identities.get(player);
    }

    void register(UUID player, String account, String role) {
        Identity updated = new Identity(player, account, role);
        if (!updated.equals(identities.put(player, updated))) markDirty();
    }

    public List<Identity> identities() {
        return identities.values().stream().sorted(ORDER).toList();
    }

    Map<UUID, Long> voters(UUID target) {
        return votes.getOrDefault(target, Map.of());
    }

    void resetIdentities() {
        identities.clear();
        mannequinsByPlayer.clear();
        playersByMannequin.clear();
        resetVotes();
    }

    void resetVotes() {
        votes.clear();
        voteRound++;
        markDirty();
    }

    public UUID mannequin(UUID player) {
        return mannequinsByPlayer.get(player);
    }

    public UUID boundPlayer(UUID mannequin) {
        return playersByMannequin.get(mannequin);
    }

    public void bind(UUID mannequin, UUID player) {
        if (player.equals(boundPlayer(mannequin))) return;
        unbind(mannequin);
        UUID previous = mannequinsByPlayer.put(player, mannequin);
        if (previous != null) playersByMannequin.remove(previous);
        playersByMannequin.put(mannequin, player);
        markDirty();
    }

    public void unbind(UUID mannequin) {
        UUID player = playersByMannequin.remove(mannequin);
        if (player != null) {
            mannequinsByPlayer.remove(player);
            markDirty();
        }
    }

    public PendingVote prepareVote(UUID voter, UUID targetMannequin) {
        UUID target = boundPlayer(targetMannequin);
        UUID voterMannequin = mannequin(voter);
        if (target == null || voterMannequin == null || identity(voter) == null || identity(target) == null) return null;
        return new PendingVote(voter, voterMannequin, target, targetMannequin, voteRound);
    }

    public void finishVote(PendingVote vote) {
        if (vote == null || vote.round() != voteRound || !vote.voterMannequin().equals(mannequin(vote.voter()))
            || !vote.target().equals(boundPlayer(vote.targetMannequin()))) return;
        votes.computeIfAbsent(vote.target(), ignored -> new HashMap<>()).merge(vote.voter(), 1L, Long::sum);
        markDirty();
    }

    @Override public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList savedIdentities = new NbtList();
        for (Identity identity : identities.values()) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Player", identity.player());
            entry.putString("Account", identity.account());
            entry.putString("Role", identity.role());
            UUID mannequin = mannequin(identity.player());
            if (mannequin != null) entry.putUuid("Mannequin", mannequin);
            savedIdentities.add(entry);
        }
        nbt.put("Identities", savedIdentities);
        NbtList savedVotes = new NbtList();
        votes.forEach((target, voters) -> voters.forEach((voter, count) -> {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Target", target);
            entry.putUuid("Voter", voter);
            entry.putLong("Count", count);
            savedVotes.add(entry);
        }));
        nbt.put("Votes", savedVotes);
        return nbt;
    }

    private static IdentityState read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        IdentityState state = new IdentityState();
        NbtList identities = nbt.getList("Identities", NbtElement.COMPOUND_TYPE);
        for (int index = 0; index < identities.size(); index++) {
            NbtCompound entry = identities.getCompound(index);
            if (!entry.containsUuid("Player")) continue;
            UUID player = entry.getUuid("Player");
            state.register(player, entry.getString("Account"), entry.getString("Role"));
            if (entry.containsUuid("Mannequin")) state.bind(entry.getUuid("Mannequin"), player);
        }
        NbtList votes = nbt.getList("Votes", NbtElement.COMPOUND_TYPE);
        for (int index = 0; index < votes.size(); index++) {
            NbtCompound entry = votes.getCompound(index);
            if (!entry.containsUuid("Target") || !entry.containsUuid("Voter")) continue;
            UUID target = entry.getUuid("Target");
            UUID voter = entry.getUuid("Voter");
            long count = entry.getLong("Count");
            if (state.identity(target) != null && state.identity(voter) != null && count > 0) {
                state.votes.computeIfAbsent(target, ignored -> new HashMap<>()).put(voter, count);
            }
        }
        state.setDirty(false);
        return state;
    }

    public record Identity(UUID player, String account, String role) {}
    public record PendingVote(UUID voter, UUID voterMannequin, UUID target, UUID targetMannequin, long round) {}
}
