package cn.blockforge.generated.pocketinspect.computer;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Desktop;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Entry;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class ComputerPackets {
    private ComputerPackets() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Command.ID, Command.CODEC);
        PayloadTypeRegistry.playC2S().register(Upload.ID, Upload.CODEC);
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
        PayloadTypeRegistry.playS2C().register(Download.ID, Download.CODEC);
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String path) {
        return new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, path));
    }

    public static final PacketCodec<RegistryByteBuf, Desktop> DESKTOP_CODEC = PacketCodec.ofStatic(
        (buf, desktop) -> {
            buf.writeBoolean(desktop.locked());
            buf.writeBoolean(desktop.hasPin());
            buf.writeVarInt(desktop.entries().size());
            for (Entry entry : desktop.entries()) {
                buf.writeUuid(entry.id());
                buf.writeUuid(entry.parent());
                buf.writeString(entry.name(), ComputerFiles.MAX_NAME);
                buf.writeEnumConstant(entry.kind());
                buf.writeVarInt(entry.size());
            }
        }, buf -> {
            boolean locked = buf.readBoolean();
            boolean hasPin = buf.readBoolean();
            int count = buf.readVarInt();
            if (count < 0 || count > ComputerFiles.MAX_FILES) throw new DecoderException("Invalid desktop size");
            var files = new ArrayList<Entry>(count);
            for (int i = 0; i < count; i++) {
                files.add(new Entry(buf.readUuid(), buf.readUuid(), buf.readString(ComputerFiles.MAX_NAME),
                    buf.readEnumConstant(Kind.class), buf.readVarInt()));
            }
            return new Desktop(locked, hasPin, files);
        });

    public enum Action { UNLOCK, SET_PIN, CLEAR_PIN, FOLDER, RENAME, BEGIN_UPLOAD, OPEN, DELETE, CANCEL }
    public enum Notice { NONE, WRONG_PIN, WAIT, INVALID, EXISTS_OR_FULL, IO, UPLOADED, READY, DELETED }

    public record Command(int sync, Action action, UUID target, String text, int size) implements CustomPayload {
        public static final Id<Command> ID = id("computer_command");
        public static final PacketCodec<RegistryByteBuf, Command> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeVarInt(data.sync);
            buf.writeEnumConstant(data.action);
            buf.writeUuid(data.target);
            buf.writeString(data.text, ComputerFiles.MAX_NAME);
            buf.writeVarInt(data.size);
        }, buf -> new Command(buf.readVarInt(), buf.readEnumConstant(Action.class), buf.readUuid(),
            buf.readString(ComputerFiles.MAX_NAME), buf.readVarInt()));
        @Override public Id<Command> getId() { return ID; }
    }

    public record Upload(int sync, boolean batchEnd, byte[] chunk) implements CustomPayload {
        public static final Id<Upload> ID = id("computer_upload");
        public static final PacketCodec<RegistryByteBuf, Upload> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeVarInt(data.sync);
            buf.writeBoolean(data.batchEnd);
            buf.writeByteArray(data.chunk);
        }, buf -> new Upload(buf.readVarInt(), buf.readBoolean(), buf.readByteArray(ComputerFiles.CHUNK)));
        @Override public Id<Upload> getId() { return ID; }
    }

    public record State(int sync, Desktop desktop, Notice notice) implements CustomPayload {
        public static final Id<State> ID = id("computer_state");
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeVarInt(data.sync);
            DESKTOP_CODEC.encode(buf, data.desktop);
            buf.writeEnumConstant(data.notice);
        }, buf -> new State(buf.readVarInt(), DESKTOP_CODEC.decode(buf), buf.readEnumConstant(Notice.class)));
        @Override public Id<State> getId() { return ID; }
    }

    public record Download(int sync, int request, UUID file, boolean done, byte[] chunk) implements CustomPayload {
        public static final Id<Download> ID = id("computer_download");
        public static final PacketCodec<RegistryByteBuf, Download> CODEC = PacketCodec.ofStatic((buf, data) -> {
            buf.writeVarInt(data.sync);
            buf.writeVarInt(data.request);
            buf.writeUuid(data.file);
            buf.writeBoolean(data.done);
            buf.writeByteArray(data.chunk);
        }, buf -> new Download(buf.readVarInt(), buf.readVarInt(), buf.readUuid(), buf.readBoolean(), buf.readByteArray(ComputerFiles.CHUNK)));
        @Override public Id<Download> getId() { return ID; }
    }
}
