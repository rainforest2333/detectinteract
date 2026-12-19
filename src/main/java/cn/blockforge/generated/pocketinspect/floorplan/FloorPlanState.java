package cn.blockforge.generated.pocketinspect.floorplan;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.*;

import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanCatalog.Group;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

final class FloorPlanState extends PersistentState {
    private static final Type<FloorPlanState> TYPE = new Type<>(FloorPlanState::new, FloorPlanState::read, DataFixTypes.LEVEL);
    FloorPlanCatalog catalog = FloorPlanCatalog.EMPTY;
    long revision;

    static FloorPlanState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, "pocket_inspect_floor_plan");
    }

    void publish(FloorPlanCatalog next) {
        if (catalog.equals(next)) return;
        catalog = next;
        revision++;
        markDirty();
    }

    private static FloorPlanState read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        FloorPlanState state = new FloorPlanState();
        List<Group> groups = new ArrayList<>();
        if (nbt.contains("Groups", NbtElement.LIST_TYPE)) {
            NbtList saved = nbt.getList("Groups", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < saved.size(); i++) {
                NbtCompound group = saved.getCompound(i);
                groups.add(new Group(group.getString("Name"), readPlan(group)));
            }
        } else {
            FloorPlan legacy = readPlan(nbt);
            if (!legacy.areas().isEmpty()) groups.add(new Group("默认组合", legacy));
        }
        FloorPlanCatalog catalog = new FloorPlanCatalog(groups);
        if (catalog.problem() == null) {
            state.catalog = catalog;
            state.revision = Math.max(0, nbt.getLong("Revision"));
        }
        return state;
    }

    private static FloorPlan readPlan(NbtCompound nbt) {
        List<Area> areas = new ArrayList<>();
        NbtList saved = nbt.getList("Areas", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < saved.size(); i++) {
            NbtCompound a = saved.getCompound(i);
            NbtList parts = a.getList("Boxes", NbtElement.INT_ARRAY_TYPE);
            List<Box> boxes = new ArrayList<>();
            for (int j = 0; j < parts.size(); j++) if (parts.get(j) instanceof net.minecraft.nbt.NbtIntArray array) {
                int[] p = array.getIntArray();
                if (p.length == 6) boxes.add(new Box(p[0], p[1], p[2], p[3], p[4], p[5]));
            }
            areas.add(new Area(a.getString("Name"), boxes, readLines(a, "Walls"), readLines(a, "Doors")));
        }
        return new FloorPlan(areas);
    }

    @Override public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putLong("Revision", revision);
        NbtList groups = new NbtList();
        for (Group group : catalog.groups()) {
            NbtCompound entry = new NbtCompound();
            entry.putString("Name", group.name());
            entry.put("Areas", writePlan(group.plan()));
            groups.add(entry);
        }
        nbt.put("Groups", groups);
        return nbt;
    }

    private static NbtList writePlan(FloorPlan plan) {
        NbtList areas = new NbtList();
        for (Area area : plan.areas()) {
            NbtCompound a = new NbtCompound();
            a.putString("Name", area.name());
            NbtList boxes = new NbtList();
            for (Box b : area.boxes()) boxes.add(new net.minecraft.nbt.NbtIntArray(new int[] {b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2()}));
            a.put("Boxes", boxes);
            a.put("Walls", writeLines(area.walls()));
            a.put("Doors", writeLines(area.doors()));
            areas.add(a);
        }
        return areas;
    }

    private static List<Line> readLines(NbtCompound area, String key) {
        NbtList saved = area.getList(key, NbtElement.INT_ARRAY_TYPE);
        List<Line> lines = new ArrayList<>();
        for (var tag : saved) if (tag instanceof net.minecraft.nbt.NbtIntArray array) {
            int[] p = array.getIntArray();
            if (p.length == 4) lines.add(new Line(new Point(p[0], p[1]), new Point(p[2], p[3])));
        }
        return lines;
    }

    private static NbtList writeLines(List<Line> lines) {
        NbtList saved = new NbtList();
        for (Line line : lines) saved.add(new net.minecraft.nbt.NbtIntArray(new int[] {line.a().x(), line.a().z(), line.b().x(), line.b().z()}));
        return saved;
    }
}
