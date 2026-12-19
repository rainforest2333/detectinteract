package cn.blockforge.generated.pocketinspect.computer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Entry;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

public final class ComputerBlockEntity extends BlockEntity {
    static final String DRIVE_DATA = "DetectDrive";
    private UUID drive = UUID.randomUUID();
    private byte[] password = new byte[0];
    private final List<Entry> entries = new ArrayList<>();
    private long passwordRevision;

    public ComputerBlockEntity(BlockPos pos, BlockState state) {
        super(ComputerRegistry.BLOCK_ENTITY, pos, state);
    }

    UUID drive() { return drive; }
    long passwordRevision() { return passwordRevision; }
    boolean hasPin() { return password.length == 32; }
    List<Entry> entries() { return List.copyOf(entries); }
    Entry entry(UUID id) {
        for (Entry entry : entries) if (entry.id().equals(id)) return entry;
        return null;
    }

    boolean folder(UUID id) {
        if (ComputerFiles.ROOT.equals(id)) return true;
        Entry found = entry(id);
        return found != null && found.kind() == Kind.FOLDER;
    }

    boolean matches(String pin) {
        return hasPin() && MessageDigest.isEqual(password, digest(pin));
    }

    void setPin(String pin) {
        password = pin.isEmpty() ? new byte[0] : digest(pin);
        passwordRevision++;
        markDirty();
    }

    private byte[] digest(String pin) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return sha.digest((drive + ":" + pin).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean canAdd(UUID parent, String name, int size) {
        return entries.size() < ComputerFiles.MAX_FILES && folder(parent) && !duplicate(parent, name, null)
            && entries.stream().mapToLong(Entry::size).sum() + size <= ComputerFiles.MAX_DISK;
    }

    private boolean duplicate(UUID parent, String name, UUID except) {
        return entries.stream().anyMatch(entry -> entry.parent().equals(parent) && !entry.id().equals(except)
            && entry.name().equalsIgnoreCase(name));
    }

    void add(Entry entry) {
        entries.add(entry);
        markDirty();
    }

    boolean rename(UUID id, String name) {
        Entry entry = entry(id);
        if (entry == null || duplicate(entry.parent(), name, id)) return false;
        entries.set(entries.indexOf(entry), new Entry(id, entry.parent(), name, entry.kind(), entry.size()));
        markDirty();
        return true;
    }

    void remove(UUID id) {
        if (entries.removeIf(entry -> entry.id().equals(id))) markDirty();
    }

    NbtCompound saveDrive() {
        NbtCompound data = new NbtCompound();
        data.putUuid("Drive", drive);
        if (hasPin()) data.putByteArray("Pin", password);
        NbtList files = new NbtList();
        for (Entry entry : entries) {
            NbtCompound tag = new NbtCompound();
            tag.putUuid("Id", entry.id());
            tag.putUuid("Parent", entry.parent());
            tag.putString("Name", entry.name());
            tag.putInt("Kind", entry.kind().ordinal());
            tag.putInt("Size", entry.size());
            files.add(tag);
        }
        data.put("Files", files);
        return data;
    }

    void loadDrive(NbtCompound data) {
        if (!data.containsUuid("Drive")) return;
        drive = data.getUuid("Drive");
        password = data.getByteArray("Pin");
        entries.clear();
        for (NbtElement element : data.getList("Files", NbtElement.COMPOUND_TYPE)) {
            NbtCompound tag = (NbtCompound) element;
            String name = ComputerFiles.cleanName(tag.getString("Name"));
            int kind = tag.getInt("Kind");
            int size = tag.getInt("Size");
            if (tag.containsUuid("Id") && tag.containsUuid("Parent") && name != null
                && kind >= 0 && kind < Kind.values().length && size >= 0 && size <= ComputerFiles.MAX_MEDIA) {
                entries.add(new Entry(tag.getUuid("Id"), tag.getUuid("Parent"), name, Kind.values()[kind], size));
            }
            if (entries.size() >= ComputerFiles.MAX_FILES) break;
        }
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        loadDrive(tag.getCompound(DRIVE_DATA));
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.put(DRIVE_DATA, saveDrive());
    }
}
