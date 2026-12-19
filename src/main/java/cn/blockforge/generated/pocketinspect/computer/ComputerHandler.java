package cn.blockforge.generated.pocketinspect.computer;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Desktop;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Entry;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Util;
import net.minecraft.util.WorldSavePath;

public final class ComputerHandler extends ScreenHandler {
    private static final Map<ServerPlayerEntity, Long> RETRY = new WeakHashMap<>();
    private final ComputerBlockEntity computer;
    private final Desktop opening;
    private boolean unlocked;
    private long revision;
    private List<Entry> lastEntries;
    private UploadFile incoming;
    private DownloadFile outgoing;
    private int chunkBudget = ComputerFiles.CHUNKS_PER_TICK * 2;

    public ComputerHandler(int sync, PlayerInventory inventory, Desktop opening) {
        this(sync, opening, null);
    }

    ComputerHandler(int sync, Desktop opening, ComputerBlockEntity computer) {
        super(ComputerRegistry.SCREEN, sync);
        this.opening = opening;
        this.computer = computer;
        unlocked = !opening.locked();
        revision = computer == null ? 0 : computer.passwordRevision();
        lastEntries = opening.entries();
    }

    public Desktop opening() { return opening; }
    @Override public ItemStack quickMove(PlayerEntity player, int slot) { return ItemStack.EMPTY; }
    @Override public boolean canUse(PlayerEntity player) {
        return computer == null || (!computer.isRemoved() && player.getWorld() == computer.getWorld()
            && player.isAlive() && !player.isSpectator() && player.canInteractWithBlockAt(computer.getPos(), 0.0));
    }
    @Override public void onClosed(PlayerEntity player) {
        stopTransfers();
        super.onClosed(player);
    }

    private void state(ServerPlayerEntity player, Notice notice) {
        lastEntries = unlocked ? computer.entries() : List.of();
        ServerPlayNetworking.send(player, new State(syncId, new Desktop(!unlocked, computer.hasPin(), lastEntries), notice));
    }

    private boolean check(ServerPlayerEntity player) {
        if (!canUse(player)) {
            stopTransfers();
            return false;
        }
        if (revision != computer.passwordRevision()) {
            stopTransfers();
            revision = computer.passwordRevision();
            unlocked = !computer.hasPin();
            state(player, Notice.NONE);
        }
        return true;
    }

    void command(ServerPlayerEntity player, Command command) {
        if (!check(player)) return;
        if (command.action() == Action.UNLOCK || command.action() == Action.CLEAR_PIN) {
            if (command.action() == Action.CLEAR_PIN && !unlocked) return;
            if (RETRY.getOrDefault(player, 0L) > Util.getMeasuringTimeMs()) {
                state(player, Notice.WAIT);
            } else if (ComputerFiles.validPin(command.text()) && computer.matches(command.text())) {
                unlocked = true;
                if (command.action() == Action.CLEAR_PIN) changePin("");
                state(player, Notice.NONE);
            } else {
                RETRY.put(player, Util.getMeasuringTimeMs() + 1500);
                state(player, Notice.WRONG_PIN);
            }
            return;
        }
        if (!unlocked) return;
        String text = command.text();
        UUID target = command.target();
        String name = ComputerFiles.cleanName(text);
        try {
            switch (command.action()) {
                case SET_PIN -> {
                    if (computer.hasPin() || !ComputerFiles.validPin(text)) state(player, Notice.INVALID);
                    else {
                        changePin(text);
                        state(player, Notice.NONE);
                    }
                }
                case FOLDER -> {
                    if (name == null) state(player, Notice.INVALID);
                    else if (!computer.canAdd(target, name, 0)) state(player, Notice.EXISTS_OR_FULL);
                    else {
                        computer.add(new Entry(UUID.randomUUID(), target, name, Kind.FOLDER, 0));
                        state(player, Notice.NONE);
                    }
                }
                case RENAME -> state(player, name == null ? Notice.INVALID
                    : computer.rename(target, name) ? Notice.NONE : Notice.EXISTS_OR_FULL);
                case BEGIN_UPLOAD -> beginUpload(player, target, name, command.size());
                case OPEN -> beginDownload(player, target, command.size());
                case DELETE -> delete(player, target);
                case CANCEL -> stopTransfers();
                default -> { }
            }
        } catch (IOException e) {
            stopTransfers();
            state(player, Notice.IO);
            DimdMod.LOGGER.warn("Computer storage operation failed", e);
        }
    }

    private void changePin(String pin) {
        computer.setPin(pin);
        revision = computer.passwordRevision();
    }

    static Path storage(ServerWorld world, ComputerBlockEntity computer) {
        return world.getServer().getSavePath(WorldSavePath.ROOT).resolve("detectinteract_media").resolve(computer.drive().toString());
    }

    private Path storage() { return storage((ServerWorld) computer.getWorld(), computer); }

    private void beginUpload(ServerPlayerEntity player, UUID parent, String name, int size) throws IOException {
        Kind kind = name == null ? null : Kind.fromName(name);
        if (incoming != null || kind == null || size <= 0 || size > ComputerFiles.MAX_MEDIA) {
            state(player, Notice.INVALID);
        } else if (!computer.canAdd(parent, name, size)) {
            state(player, Notice.EXISTS_OR_FULL);
        } else {
            Path folder = Files.createDirectories(storage());
            Path temp = Files.createTempFile(folder, "upload-", ".part");
            try {
                incoming = new UploadFile(new Entry(UUID.randomUUID(), parent, name, kind, size), temp, Files.newOutputStream(temp));
            } catch (IOException e) {
                Files.deleteIfExists(temp);
                throw e;
            }
            state(player, Notice.READY);
        }
    }

    void upload(ServerPlayerEntity player, byte[] chunk, boolean batchEnd) {
        if (!check(player) || !unlocked || incoming == null) return;
        UploadFile upload = incoming;
        if (chunk.length == 0 || chunk.length > upload.entry.size() - upload.received || --chunkBudget < 0) {
            stopTransfers();
            state(player, Notice.INVALID);
            return;
        }
        try {
            upload.output.write(chunk);
            upload.received += chunk.length;
            upload.acknowledge |= batchEnd;
            upload.lastActivity = Util.getMeasuringTimeMs();
            if (upload.received == upload.entry.size()) {
                upload.output.close();
                Entry entry = upload.entry;
                if (computer.canAdd(entry.parent(), entry.name(), entry.size())) {
                    Files.move(upload.temp, storage().resolve(entry.id().toString()), StandardCopyOption.ATOMIC_MOVE);
                    incoming = null;
                    computer.add(entry);
                    state(player, Notice.UPLOADED);
                } else {
                    stopTransfers();
                    state(player, Notice.EXISTS_OR_FULL);
                }
            }
        } catch (IOException e) {
            stopTransfers();
            state(player, Notice.IO);
            DimdMod.LOGGER.warn("Computer upload failed", e);
        }
    }

    private void beginDownload(ServerPlayerEntity player, UUID id, int request) throws IOException {
        stopTransfers();
        Entry entry = computer.entry(id);
        if (entry == null || entry.kind() == Kind.FOLDER) {
            state(player, Notice.INVALID);
            return;
        }
        Path path = storage().resolve(id.toString());
        if (!Files.isRegularFile(path) || Files.size(path) != entry.size()) {
            state(player, Notice.IO);
            return;
        }
        outgoing = new DownloadFile(entry, request, Files.newInputStream(path));
    }

    private void delete(ServerPlayerEntity player, UUID id) throws IOException {
        Entry entry = computer.entry(id);
        if (entry == null || computer.entries().stream().anyMatch(file -> file.parent().equals(id))) {
            state(player, Notice.INVALID);
            return;
        }
        if (entry.kind() != Kind.FOLDER) Files.deleteIfExists(storage().resolve(id.toString()));
        computer.remove(id);
        state(player, Notice.DELETED);
    }

    void tick(ServerPlayerEntity player) {
        chunkBudget = ComputerFiles.CHUNKS_PER_TICK * 2;
        if (!check(player) || !unlocked) return;
        if (!lastEntries.equals(computer.entries())) state(player, Notice.NONE);
        try {
            if (incoming != null && Util.getMeasuringTimeMs() - incoming.lastActivity > 30000) {
                stopTransfers();
                state(player, Notice.IO);
            }
            if (incoming != null && incoming.acknowledge) {
                incoming.acknowledge = false;
                state(player, Notice.READY);
            }
            DownloadFile download = outgoing;
            for (int i = 0; i < ComputerFiles.CHUNKS_PER_TICK && outgoing != null; i++) {
                int requested = Math.min(ComputerFiles.CHUNK, download.remaining);
                byte[] bytes = download.input.readNBytes(requested);
                if (bytes.length != requested) throw new IOException("Truncated computer file");
                download.remaining -= bytes.length;
                boolean done = download.remaining == 0;
                ServerPlayNetworking.send(player, new Download(syncId, download.request, download.entry.id(), done, bytes));
                if (done) {
                    download.input.close();
                    outgoing = null;
                }
            }
        } catch (IOException e) {
            stopTransfers();
            state(player, Notice.IO);
        }
    }

    void stopTransfers() {
        if (incoming != null) {
            try { incoming.output.close(); } catch (IOException ignored) { }
            try { Files.deleteIfExists(incoming.temp); } catch (IOException ignored) { }
            incoming = null;
        }
        if (outgoing != null) {
            try { outgoing.input.close(); } catch (IOException ignored) { }
            outgoing = null;
        }
    }

    private static final class UploadFile {
        final Entry entry;
        final Path temp;
        final OutputStream output;
        int received;
        boolean acknowledge;
        long lastActivity = Util.getMeasuringTimeMs();
        UploadFile(Entry entry, Path temp, OutputStream output) {
            this.entry = entry;
            this.temp = temp;
            this.output = output;
        }
    }

    private static final class DownloadFile {
        final Entry entry;
        final int request;
        final InputStream input;
        int remaining;
        DownloadFile(Entry entry, int request, InputStream input) {
            this.entry = entry;
            this.request = request;
            this.input = input;
            remaining = entry.size();
        }
    }
}
