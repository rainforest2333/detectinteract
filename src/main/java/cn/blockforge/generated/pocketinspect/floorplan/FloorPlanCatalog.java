package cn.blockforge.generated.pocketinspect.floorplan;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** All named floor plans in one dimension. A viewer receives at most one group. */
public record FloorPlanCatalog(List<Group> groups) {
    public static final int MAX_GROUPS = 64;
    public static final FloorPlanCatalog EMPTY = new FloorPlanCatalog(List.of());

    public FloorPlanCatalog { groups = List.copyOf(groups); }

    public record Group(String name, FloorPlan plan) {}

    public int at(double x, double y, double z) {
        for (int i = 0; i < groups.size(); i++) if (groups.get(i).plan().at(x, y, z) >= 0) return i;
        return -1;
    }

    public FloorPlanCatalog view(int group) {
        return group < 0 ? EMPTY : new FloorPlanCatalog(List.of(groups.get(group)));
    }

    public String nameProblem(String name, int except) {
        if (!validName(name)) return "group_name_invalid";
        String key = nameKey(name);
        for (int i = 0; i < groups.size(); i++) {
            if (i != except && nameKey(groups.get(i).name()).equals(key)) return "group_name_taken";
        }
        return null;
    }

    public String problem() {
        if (groups.size() > MAX_GROUPS) return "limit";
        Set<String> names = new HashSet<>();
        List<Area> all = new ArrayList<>();
        for (Group group : groups) {
            if (!validName(group.name())) return "group_name_invalid";
            if (!names.add(nameKey(group.name()))) return "group_name_taken";
            all.addAll(group.plan().areas());
        }
        // Keep the world-wide size and overlap rules: a position must resolve to at most one group.
        return new FloorPlan(all).problem();
    }

    private static boolean validName(String name) {
        return !name.isBlank() && name.equals(name.strip()) && name.length() <= MAX_NAME
            && name.chars().noneMatch(c -> Character.isISOControl(c) || c == '§');
    }

    private static String nameKey(String name) { return name.toLowerCase(Locale.ROOT); }
}
