package cn.blockforge.generated.pocketinspect.floorplan;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanCatalog.Group;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class FloorPlanPackets {
    private FloorPlanPackets() {}

    static void register() {
        PayloadTypeRegistry.playC2S().register(Query.ID, Query.CODEC);
        PayloadTypeRegistry.playC2S().register(Publish.ID, Publish.CODEC);
        PayloadTypeRegistry.playS2C().register(Snapshot.ID, Snapshot.CODEC);
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> id(String name) {
        return new CustomPayload.Id<>(Identifier.of(DimdMod.MOD_ID, "floor_plan_groups_" + name));
    }

    public record Query(UUID session, boolean edit, Identifier dimension, long revision, int group) implements CustomPayload {
        public static final Id<Query> ID = id("query");
        static final PacketCodec<RegistryByteBuf, Query> CODEC = PacketCodec.ofStatic((b, p) -> {
            b.writeUuid(p.session); b.writeBoolean(p.edit); b.writeIdentifier(p.dimension); b.writeLong(p.revision); b.writeVarInt(p.group);
        }, b -> new Query(b.readUuid(), b.readBoolean(), b.readIdentifier(), b.readLong(), b.readVarInt()));
        @Override public Id<Query> getId() { return ID; }
    }

    public record Publish(UUID session, Identifier dimension, long revision, FloorPlanCatalog catalog) implements CustomPayload {
        public static final Id<Publish> ID = id("publish");
        static final PacketCodec<RegistryByteBuf, Publish> CODEC = PacketCodec.ofStatic((b, p) -> {
            b.writeUuid(p.session); b.writeIdentifier(p.dimension); b.writeLong(p.revision); writeCatalog(b, p.catalog);
        }, b -> new Publish(b.readUuid(), b.readIdentifier(), b.readLong(), readCatalog(b)));
        @Override public Id<Publish> getId() { return ID; }
    }

    /** Null catalog means the viewer's revision and group are still current, or a publish failed. */
    public record Snapshot(UUID session, Identifier dimension, long revision, int group, boolean edit, boolean published,
                           String error, FloorPlanCatalog catalog) implements CustomPayload {
        public static final Id<Snapshot> ID = id("snapshot");
        static final PacketCodec<RegistryByteBuf, Snapshot> CODEC = PacketCodec.ofStatic((b, p) -> {
            b.writeUuid(p.session); b.writeIdentifier(p.dimension); b.writeLong(p.revision); b.writeVarInt(p.group);
            b.writeBoolean(p.edit); b.writeBoolean(p.published); b.writeString(p.error, 24); b.writeBoolean(p.catalog != null);
            if (p.catalog != null) writeCatalog(b, p.catalog);
        }, b -> new Snapshot(b.readUuid(), b.readIdentifier(), b.readLong(), b.readVarInt(), b.readBoolean(),
            b.readBoolean(), b.readString(24), b.readBoolean() ? readCatalog(b) : null));
        @Override public Id<Snapshot> getId() { return ID; }
    }

    private static void writeCatalog(RegistryByteBuf b, FloorPlanCatalog catalog) {
        b.writeVarInt(catalog.groups().size());
        for (Group group : catalog.groups()) {
            b.writeString(group.name(), MAX_NAME);
            writePlan(b, group.plan());
        }
    }

    private static FloorPlanCatalog readCatalog(RegistryByteBuf b) {
        int size = count(b, FloorPlanCatalog.MAX_GROUPS);
        List<Group> groups = new ArrayList<>(size);
        Budget budget = new Budget();
        for (int i = 0; i < size; i++) groups.add(new Group(b.readString(MAX_NAME), readPlan(b, budget)));
        return new FloorPlanCatalog(groups);
    }

    private static final class Budget {
        int areas = MAX_AREAS, boxes = MAX_BOXES, walls = MAX_LINES, doors = MAX_LINES;
    }

    private static void writePlan(RegistryByteBuf b, FloorPlan plan) {
        b.writeVarInt(plan.areas().size());
        for (Area area : plan.areas()) {
            b.writeString(area.name(), MAX_NAME);
            b.writeVarInt(area.boxes().size());
            for (Box p : area.boxes()) {
                b.writeInt(p.x1()); b.writeInt(p.y1()); b.writeInt(p.z1());
                b.writeInt(p.x2()); b.writeInt(p.y2()); b.writeInt(p.z2());
            }
            writeLines(b, area.walls()); writeLines(b, area.doors());
        }
    }

    private static FloorPlan readPlan(RegistryByteBuf b, Budget budget) {
        int count = count(b, budget.areas);
        budget.areas -= count;
        List<Area> areas = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = b.readString(MAX_NAME);
            int parts = count(b, budget.boxes);
            budget.boxes -= parts;
            List<Box> boxes = new ArrayList<>(parts);
            for (int j = 0; j < parts; j++) boxes.add(new Box(b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt()));
            List<Line> walls = readLines(b, budget.walls), doors = readLines(b, budget.doors);
            budget.walls -= walls.size(); budget.doors -= doors.size();
            areas.add(new Area(name, boxes, walls, doors));
        }
        return new FloorPlan(areas);
    }

    private static void writeLines(RegistryByteBuf b, List<Line> lines) {
        b.writeVarInt(lines.size());
        for (Line p : lines) {
            b.writeInt(p.a().x()); b.writeInt(p.a().z()); b.writeInt(p.b().x()); b.writeInt(p.b().z());
        }
    }

    private static List<Line> readLines(RegistryByteBuf b, int max) {
        int size = count(b, max);
        List<Line> lines = new ArrayList<>(size);
        for (int i = 0; i < size; i++) lines.add(new Line(new Point(b.readInt(), b.readInt()), new Point(b.readInt(), b.readInt())));
        return lines;
    }

    private static int count(RegistryByteBuf b, int max) {
        int size = b.readVarInt();
        if (size < 0 || size > max) throw new DecoderException("Invalid floor plan count");
        return size;
    }
}
