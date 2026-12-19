package cn.blockforge.generated.pocketinspect.floorplan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** World coordinates, independent of GUI zoom and Minecraft blocks. */
public record FloorPlan(List<Area> areas) {
    public static final int MAX_AREAS = 64, MAX_BOXES = 128, MAX_LINES = 256, MAX_NAME = 32;
    public static final FloorPlan EMPTY = new FloorPlan(List.of());
    private static final double EPS = 1e-8;

    public FloorPlan { areas = List.copyOf(areas); }

    public record Point(int x, int z) {}

    public record Line(Point a, Point b) {
        public boolean valid() { return !a.equals(b) && coordinate(a.x) && coordinate(a.z) && coordinate(b.x) && coordinate(b.z); }
        public double length() { return Math.hypot(b.x - a.x, b.z - a.z); }
        public boolean sameLine(Line other) { return equals(other) || a.equals(other.b) && b.equals(other.a); }
    }

    public record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        public static Box between(int ax, int ay, int az, int bx, int by, int bz) {
            return new Box(Math.min(ax, bx), Math.min(ay, by), Math.min(az, bz), Math.max(ax, bx), Math.max(ay, by), Math.max(az, bz));
        }
        public boolean valid() {
            return x1 < x2 && z1 < z2 && y1 <= y2 && y1 >= -2048 && y2 <= 2047
                && coordinate(x1) && coordinate(x2) && coordinate(z1) && coordinate(z2);
        }
        public boolean contains(double x, double y, double z) {
            return x >= x1 && x < x2 && z >= z1 && z < z2 && y >= y1 && y < y2 + 1;
        }
        public boolean onPlan(double x, double z) { return x >= x1 && x <= x2 && z >= z1 && z <= z2; }
        public boolean overlaps(Box other) {
            return yOverlaps(other) && Math.max(x1, other.x1) < Math.min(x2, other.x2) && Math.max(z1, other.z1) < Math.min(z2, other.z2);
        }
        public boolean touches(Box other) {
            return yOverlaps(other) && ((x1 == other.x2 || x2 == other.x1) && Math.max(z1, other.z1) < Math.min(z2, other.z2)
                || (z1 == other.z2 || z2 == other.z1) && Math.max(x1, other.x1) < Math.min(x2, other.x2));
        }
        private boolean yOverlaps(Box other) { return Math.max(y1, other.y1) <= Math.min(y2, other.y2); }
    }

    public record Area(String name, List<Box> boxes, List<Line> walls, List<Line> doors) {
        public Area {
            boxes = List.copyOf(boxes);
            walls = List.copyOf(walls);
            doors = List.copyOf(doors);
        }
        public boolean contains(double x, double y, double z) { return boxes.stream().anyMatch(b -> b.contains(x, y, z)); }
        public boolean onPlan(double x, double z) { return boxes.stream().anyMatch(b -> b.onPlan(x, z)); }
        public boolean adjacent(Area other) { return boxes.stream().anyMatch(box -> other.boxes.stream().anyMatch(box::touches)); }
        public Area renamed(String value) { return new Area(value, boxes, walls, doors); }
        public Area withLines(List<Line> newWalls, List<Line> newDoors) { return new Area(name, boxes, newWalls, newDoors); }
        public boolean coversWall(Line wall) {
            if (!wall.valid()) return false;
            List<Range> ranges = new ArrayList<>();
            for (Box box : boxes) {
                Range x = slab(wall.a.x, wall.b.x - wall.a.x, box.x1, box.x2);
                Range z = slab(wall.a.z, wall.b.z - wall.a.z, box.z1, box.z2);
                if (x == null || z == null) continue;
                double low = Math.max(x.low, z.low), high = Math.min(x.high, z.high);
                if (low <= high) ranges.add(new Range(low, high));
            }
            return covered(ranges);
        }
        public boolean supportsDoor(Line door, List<Line> outline) {
            if (!door.valid()) return false;
            List<Range> ranges = new ArrayList<>();
            for (Line wall : walls) addOverlap(door, wall, ranges);
            for (Line edge : outline) addOverlap(door, edge, ranges);
            return covered(ranges);
        }

        /** Extract union edges and drop shared seams, including partial edge contacts. */
        public List<Line> outline() {
            TreeSet<Integer> xs = new TreeSet<>(), zs = new TreeSet<>();
            for (Box b : boxes) { xs.add(b.x1); xs.add(b.x2); zs.add(b.z1); zs.add(b.z2); }
            int[] x = xs.stream().mapToInt(Integer::intValue).toArray();
            int[] z = zs.stream().mapToInt(Integer::intValue).toArray();
            int[][] counts = new int[x.length][z.length];
            for (Box b : boxes) {
                int left = java.util.Arrays.binarySearch(x, b.x1), right = java.util.Arrays.binarySearch(x, b.x2);
                int top = java.util.Arrays.binarySearch(z, b.z1), bottom = java.util.Arrays.binarySearch(z, b.z2);
                counts[left][top]++; counts[right][top]--; counts[left][bottom]--; counts[right][bottom]++;
            }
            for (int i = 0; i < x.length; i++) for (int j = 0; j < z.length; j++) {
                counts[i][j] += (i > 0 ? counts[i - 1][j] : 0) + (j > 0 ? counts[i][j - 1] : 0)
                    - (i > 0 && j > 0 ? counts[i - 1][j - 1] : 0);
            }
            List<Line> result = new ArrayList<>();
            for (int i = 0; i < x.length; i++) {
                int start = -1;
                for (int j = 0; j < z.length; j++) {
                    boolean visible = j + 1 < z.length && ((i > 0 && counts[i - 1][j] > 0) != (counts[i][j] > 0));
                    if (visible && start < 0) start = j;
                    if (!visible && start >= 0) { result.add(edge(x[i], z[start], z[j], true)); start = -1; }
                }
            }
            for (int j = 0; j < z.length; j++) {
                int start = -1;
                for (int i = 0; i < x.length; i++) {
                    boolean visible = i + 1 < x.length && ((j > 0 && counts[i][j - 1] > 0) != (counts[i][j] > 0));
                    if (visible && start < 0) start = i;
                    if (!visible && start >= 0) { result.add(edge(z[j], x[start], x[i], false)); start = -1; }
                }
            }
            return result;
        }
    }

    public int at(double x, double y, double z) {
        for (int i = 0; i < areas.size(); i++) if (areas.get(i).contains(x, y, z)) return i;
        return -1;
    }

    /** Return a localized error suffix, or null. Also used on the server before publishing. */
    public String problem() {
        if (areas.size() > MAX_AREAS || areas.stream().mapToInt(a -> a.boxes.size()).sum() > MAX_BOXES
            || areas.stream().mapToInt(a -> a.walls.size()).sum() > MAX_LINES
            || areas.stream().mapToInt(a -> a.doors.size()).sum() > MAX_LINES) return "limit";
        List<Box> seen = new ArrayList<>();
        for (Area area : areas) {
            if (area.name.length() > MAX_NAME || area.name.chars().anyMatch(c -> Character.isISOControl(c) || c == '§')) return "invalid_name";
            if (area.boxes.isEmpty()) return "invalid_box";
            for (Box b : area.boxes) {
                if (!b.valid()) return "invalid_box";
                for (Box s : seen) if (b.overlaps(s)) return "overlap";
                seen.add(b);
            }
            Set<Box> connected = new HashSet<>();
            connected.add(area.boxes.getFirst());
            for (int n = 0; n < area.boxes.size() && connected.size() < area.boxes.size(); n++) {
                for (Box b : area.boxes) if (connected.stream().anyMatch(b::touches)) connected.add(b);
            }
            if (connected.size() != area.boxes.size()) return "not_adjacent";
            for (Line wall : area.walls) if (!area.coversWall(wall)) return "invalid_wall";
            List<Line> outline = area.doors.isEmpty() ? List.of() : area.outline();
            for (int i = 0; i < area.doors.size(); i++) {
                Line door = area.doors.get(i);
                if (!area.supportsDoor(door, outline)) return "invalid_door";
                for (int j = 0; j < i; j++) {
                    Range overlap = projection(door, area.doors.get(j));
                    if (overlap != null && overlap.high - overlap.low > EPS) return "door_overlap";
                }
            }
        }
        return null;
    }

    private static boolean coordinate(int number) { return number >= -30_000_000 && number <= 30_000_000; }
    private static Line edge(int fixed, int a, int b, boolean vertical) {
        return vertical ? new Line(new Point(fixed, a), new Point(fixed, b)) : new Line(new Point(a, fixed), new Point(b, fixed));
    }
    private record Range(double low, double high) {}
    private static Range slab(int start, int delta, int min, int max) {
        if (delta == 0) return start >= min && start <= max ? new Range(0, 1) : null;
        double a = (min - start) / (double) delta, b = (max - start) / (double) delta;
        return new Range(Math.max(0, Math.min(a, b)), Math.min(1, Math.max(a, b)));
    }
    private static boolean covered(List<Range> ranges) {
        ranges.sort(Comparator.comparingDouble(Range::low));
        double end = 0;
        for (Range r : ranges) {
            if (r.low > end + EPS) return false;
            end = Math.max(end, r.high);
            if (end >= 1 - EPS) return true;
        }
        return false;
    }
    private static void addOverlap(Line basis, Line other, List<Range> ranges) {
        Range p = projection(basis, other);
        if (p != null && p.high >= p.low) ranges.add(p);
    }
    private static Range projection(Line basis, Line other) {
        long dx = basis.b.x - basis.a.x, dz = basis.b.z - basis.a.z;
        long ax = other.a.x - basis.a.x, az = other.a.z - basis.a.z;
        long bx = other.b.x - basis.a.x, bz = other.b.z - basis.a.z;
        if (dx * az != dz * ax || dx * bz != dz * bx) return null;
        double a = Math.abs(dx) >= Math.abs(dz) ? ax / (double) dx : az / (double) dz;
        double b = Math.abs(dx) >= Math.abs(dz) ? bx / (double) dx : bz / (double) dz;
        return new Range(Math.max(0, Math.min(a, b)), Math.min(1, Math.max(a, b)));
    }
}
