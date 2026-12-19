package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.math.RotationAxis;

final class FloorPlanMap {
    private static final int BLACK = 0xff000000, INK = 0xffd9e2e8, BLUE = 0xff81c9ed, GOLD = 0xffffc861;
    private static final int PREVIEW_GRID = 0xff171c21, HUD_GRID = 0xff252e34;
    private final Map<Area, List<Line>> outlines = new HashMap<>();
    private int left, top, right, bottom;
    private double cx, cz, scale = 1;
    private List<Area> minimapAreas;
    private double minX, minZ, maxX, maxZ;

    void viewport(int x1, int y1, int x2, int y2) { left = x1; top = y1; right = x2; bottom = y2; }
    int middleX() { return (left + right) / 2; }
    int middleY() { return (top + bottom) / 2; }
    boolean inside(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
    double worldX(double x) { return (x - middleX()) / scale + cx; }
    double worldZ(double y) { return (y - middleY()) / scale + cz; }
    private double px(double x) { return middleX() + (x - cx) * scale; }
    private double py(double z) { return middleY() + (z - cz) * scale; }

    void fit(List<Area> areas, double fallbackX, double fallbackZ) {
        int padding = 42;
        double minX = Double.POSITIVE_INFINITY, minZ = minX, maxX = -minX, maxZ = -minX;
        List<Box> boxes = new ArrayList<>();
        for (Area area : areas) boxes.addAll(area.boxes());
        for (Box b : boxes) {
            minX = Math.min(minX, b.x1()); minZ = Math.min(minZ, b.z1());
            maxX = Math.max(maxX, b.x2()); maxZ = Math.max(maxZ, b.z2());
        }
        if (boxes.isEmpty()) { cx = fallbackX; cz = fallbackZ; scale = 8; return; }
        cx = (minX + maxX) / 2; cz = (minZ + maxZ) / 2;
        scale = Math.max(1e-7, Math.min(28, Math.min(Math.max(8, right - left - padding) / Math.max(1, maxX - minX),
            Math.max(8, bottom - top - padding) / Math.max(1, maxZ - minZ))));
    }

    void zoom(double x, double y, double steps) {
        double wx = worldX(x), wz = worldZ(y);
        scale = Math.clamp(scale * Math.pow(1.28, steps), 1e-7, 96);
        cx += wx - worldX(x); cz += wz - worldZ(y);
        clampCenter();
    }

    void pan(double x, double y) { cx -= x / scale; cz -= y / scale; clampCenter(); }

    private void clampCenter() { cx = Math.clamp(cx, -60_000_000, 60_000_000); cz = Math.clamp(cz, -60_000_000, 60_000_000); }

    void drawPreview(DrawContext g, TextRenderer font, List<Area> areas, int selected,
                     double playerX, double playerZ, float yaw, Line selectedLine) {
        if (right <= left || bottom <= top) return;
        g.enableScissor(left, top, right, bottom);
        g.fill(left, top, right, bottom, BLACK);
        int spacing = 1;
        while (spacing * scale < 14) spacing *= 2;
        drawPlan(g, font, areas, selected, spacing, false);
        if (selectedLine != null) stroke(g, selectedLine, GOLD, 3);
        double playerMapX = px(playerX), playerMapY = py(playerZ);
        if (inside(playerMapX, playerMapY)) drawPlayerArrow(g, playerMapX, playerMapY, yaw, 0.75f);
        int bar = Math.max(1, (int) Math.round(spacing * scale));
        int bottomY = bottom - 8;
        g.fill(left + 8, bottomY - 11, left + 17 + bar, bottomY + 4, BLACK);
        g.fill(left + 12, bottomY, left + 12 + bar, bottomY + 1, BLUE);
        g.fill(left + 12, bottomY - 2, left + 13, bottomY + 2, BLUE);
        g.fill(left + 11 + bar, bottomY - 2, left + 12 + bar, bottomY + 2, BLUE);
        g.drawText(font, Text.translatable("gui.pocket_inspect.floor_plan.scale", spacing), left + 12, bottomY - 10, INK, false);
        g.drawCenteredTextWithShadow(font, "N", right - 12, top + 7, INK);
        edge(g, right - 12, top + 25, right - 12, top + 18, BLUE, 1);
        edge(g, right - 14, top + 21, right - 12, top + 18, BLUE, 1);
        edge(g, right - 10, top + 21, right - 12, top + 18, BLUE, 1);
        g.disableScissor();
        g.drawBorder(left, top, right - left, bottom - top, 0xff6d8594);
    }

    void drawMinimap(DrawContext g, TextRenderer font, List<Area> areas, double x, double z, float yaw) {
        cx = x;
        cz = z;
        if (minimapAreas != areas) {
            minimapAreas = areas;
            minX = minZ = Double.POSITIVE_INFINITY;
            maxX = maxZ = Double.NEGATIVE_INFINITY;
            for (Area area : areas) for (Box box : area.boxes()) {
                minX = Math.min(minX, box.x1()); minZ = Math.min(minZ, box.z1());
                maxX = Math.max(maxX, box.x2()); maxZ = Math.max(maxZ, box.z2());
            }
        }
        // Keep the player centered, zooming out when needed to include the whole group.
        double radius = Math.max(Math.max(x - minX, maxX - x), Math.max(z - minZ, maxZ - z));
        int size = right - left;
        scale = Math.min(size / 48.0, (size / 2.0 - 4) / Math.max(1, radius));
        int spacing = 8;
        while (spacing * scale < 8) spacing *= 2;
        g.fill(left - 3, top - 3, right + 3, bottom + 3, 0xf2121418);
        g.drawBorder(left - 3, top - 3, right - left + 6, bottom - top + 6, 0xff090a0c);
        g.enableScissor(left, top, right, bottom);
        g.fill(left, top, right, bottom, 0xff141a1e);
        drawPlan(g, font, areas, -1, spacing, true);
        drawPlayerArrow(g, middleX(), middleY(), yaw, 0.5f);
        g.disableScissor();
        g.drawBorder(left - 1, top - 1, right - left + 2, bottom - top + 2, 0xff677178);
        compass(g, font, "N", middleX(), top + 1, GOLD);
        compass(g, font, "S", middleX(), bottom - 10, INK);
        compass(g, font, "W", left + 5, middleY() - 4, INK);
        compass(g, font, "E", right - 6, middleY() - 4, INK);
    }

    private static void compass(DrawContext g, TextRenderer font, String letter, int x, int y, int color) {
        g.fill(x - 5, y - 1, x + 6, y + 9, 0xe6121418);
        g.drawCenteredTextWithShadow(font, letter, x, y, color);
    }

    private void drawPlan(DrawContext g, TextRenderer font, List<Area> areas, int selected, int spacing, boolean minimap) {
        outlines.keySet().retainAll(areas);
        for (int i = 0; i < areas.size(); i++) if (i != selected) shade(g, areas.get(i), minimap ? 0xff35443e : 0xff151e23);
        if (selected >= 0) shade(g, areas.get(selected), 0xff183340);
        grid(g, spacing, minimap ? HUD_GRID : PREVIEW_GRID);
        int color = minimap ? 0xffb8c1ae : INK;
        for (int i = 0; i < areas.size(); i++) if (i != selected) drawArea(g, font, areas.get(i), color, minimap);
        if (selected >= 0) drawArea(g, font, areas.get(selected), BLUE, minimap);
    }

    private void grid(DrawContext g, int step, int color) {
        for (double x = Math.ceil(worldX(left) / step) * step; x < worldX(right); x += step) {
            int p = (int) Math.round(px(x));
            g.fill(p, top, p + 1, bottom, color);
        }
        for (double z = Math.ceil(worldZ(top) / step) * step; z < worldZ(bottom); z += step) {
            int p = (int) Math.round(py(z));
            g.fill(left, p, right, p + 1, color);
        }
    }

    private void shade(DrawContext g, Area a, int color) { for (Box b : a.boxes()) box(g, b, color); }

    private void box(DrawContext g, Box b, int color) {
        double x1 = px(b.x1()), x2 = px(b.x2()), y1 = py(b.z1()), y2 = py(b.z2());
        if (x1 >= right || x2 <= left || y1 >= bottom || y2 <= top) return;
        g.fill((int) Math.round(Math.max(left, x1)), (int) Math.round(Math.max(top, y1)),
            (int) Math.round(Math.min(right, x2)), (int) Math.round(Math.min(bottom, y2)), color);
    }

    private void drawArea(DrawContext g, TextRenderer font, Area area, int color, boolean minimap) {
        for (Line edge : outlines.computeIfAbsent(area, Area::outline)) cutLine(g, edge, area.doors(), color, minimap ? 2 : 3);
        for (Line wall : area.walls()) cutLine(g, wall, area.doors(), color, minimap ? 1 : 2);
        for (Line door : area.doors()) drawDoor(g, door, color);
        if (minimap || area.name().isBlank()) return;
        Box b = area.boxes().stream().max(Comparator.comparingDouble(p -> (p.x2() - p.x1()) * (double) (p.z2() - p.z1()))).orElseThrow();
        double x = px((b.x1() + b.x2()) / 2.0), y = py((b.z1() + b.z2()) / 2.0);
        int half = (font.getWidth(area.name()) + 1) / 2;
        if (x + half >= left && x - half < right && y + 6 >= top && y - 6 < bottom) {
            g.fill((int) x - half - 3, (int) y - 6, (int) x + half + 3, (int) y + 6, 0xe6000000);
            g.drawText(font, area.name(), (int) x - half, (int) y - 4, color, false);
        }
    }

    private void cutLine(DrawContext g, Line line, List<Line> doors, int color, int thickness) {
        if (doors.isEmpty()) { stroke(g, line, color, thickness); return; }
        double ax = line.a().x(), az = line.a().z(), dx = line.b().x() - ax, dz = line.b().z() - az;
        List<double[]> holes = new ArrayList<>();
        for (Line door : doors) {
            double x1 = door.a().x() - ax, z1 = door.a().z() - az, x2 = door.b().x() - ax, z2 = door.b().z() - az;
            if (dx * z1 != dz * x1 || dx * z2 != dz * x2) continue;
            double t1 = Math.abs(dx) >= Math.abs(dz) ? x1 / dx : z1 / dz;
            double t2 = Math.abs(dx) >= Math.abs(dz) ? x2 / dx : z2 / dz;
            double lo = Math.max(0, Math.min(t1, t2)), hi = Math.min(1, Math.max(t1, t2));
            if (lo < hi) holes.add(new double[]{lo, hi});
        }
        holes.sort(Comparator.comparingDouble(h -> h[0]));
        double start = 0;
        for (double[] h : holes) {
            if (start < h[0]) edge(g, px(ax + dx * start), py(az + dz * start), px(ax + dx * h[0]), py(az + dz * h[0]), color, thickness);
            start = Math.max(start, h[1]);
        }
        if (start < 1) edge(g, px(ax + dx * start), py(az + dz * start), px(ax + dx), py(az + dz), color, thickness);
    }

    private void drawDoor(DrawContext g, Line door, int color) {
        double x = px(door.a().x()), y = py(door.a().z()), dx = px(door.b().x()) - x, dy = py(door.b().z()) - y;
        edge(g, x, y, x - dy, y + dx, color, 2);
        double prevX = x + dx, prevY = y + dy;
        for (int i = 1; i <= 16; i++) {
            double angle = Math.PI * i / 32, cos = Math.cos(angle), sin = Math.sin(angle);
            double nextX = x + dx * cos - dy * sin, nextY = y + dx * sin + dy * cos;
            edge(g, prevX, prevY, nextX, nextY, color, 1);
            prevX = nextX; prevY = nextY;
        }
    }

    double distance(Line l, double x, double y) {
        double ax = px(l.a().x()), ay = py(l.a().z()), dx = px(l.b().x()) - ax, dy = py(l.b().z()) - ay;
        double t = Math.clamp(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0, 1);
        return Math.hypot(x - ax - dx * t, y - ay - dy * t);
    }

    private static void drawPlayerArrow(DrawContext g, double x, double y, float yaw, float sizeScale) {
        var matrices = g.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.toRadians(yaw + 180)));
        matrices.scale(sizeScale, sizeScale, 1.0f);
        var pose = matrices.peek().getPositionMatrix();
        var vertices = g.getVertexConsumers().getBuffer(RenderLayer.getGui());
        int blue = 0xff107bd2;
        // Start at the notch so the quad splits along the notch-to-tip diagonal.
        vertices.vertex(pose, 0, 1.5f, 0).color(blue);
        vertices.vertex(pose, 5.25f, 5, 0).color(blue);
        vertices.vertex(pose, 0, -9, 0).color(blue);
        vertices.vertex(pose, -5.25f, 5, 0).color(blue);
        matrices.pop();
    }

    private void stroke(DrawContext g, Line l, int color, int thickness) {
        edge(g, px(l.a().x()), py(l.a().z()), px(l.b().x()), py(l.b().z()), color, thickness);
    }

    private void edge(DrawContext g, double x, double y, double ex, double ey, int color, int thickness) {
        // Clip in double precision before handing coordinates to the GUI matrices.
        double dx = ex - x, dy = ey - y;
        double t1 = 0, t2 = 1;
        if (dx == 0) { if (x < left - 3 || x > right + 3) return; }
        else {
            double a = (left - 3 - x) / dx, b = (right + 3 - x) / dx;
            t1 = Math.max(t1, Math.min(a, b)); t2 = Math.min(t2, Math.max(a, b));
        }
        if (dy == 0) { if (y < top - 3 || y > bottom + 3) return; }
        else {
            double a = (top - 3 - y) / dy, b = (bottom + 3 - y) / dy;
            t1 = Math.max(t1, Math.min(a, b)); t2 = Math.min(t2, Math.max(a, b));
        }
        if (t2 <= t1) return;
        var m = g.getMatrices();
        m.push();
        m.translate(x + dx * t1, y + dy * t1, 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.atan2(dy, dx)));
        m.translate(0, -thickness / 2.0, 0);
        g.fill(0, 0, Math.max(1, (int) Math.round(Math.hypot(dx, dy) * (t2 - t1))), thickness, color);
        m.pop();
    }
}
