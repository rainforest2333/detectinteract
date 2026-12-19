package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.client.FloorPlanScreen.Mode;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.Area;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.Box;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.Line;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.Point;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class FloorPlanSelection {
    private static final RenderLayer DASHES = RenderLayer.of("pocket_inspect_region_dashes", VertexFormats.LINES,
        VertexFormat.DrawMode.LINES, 4096, RenderLayer.MultiPhaseParameters.builder()
            .program(RenderPhase.LINES_PROGRAM).layering(RenderPhase.VIEW_OFFSET_Z_LAYERING)
            .cull(RenderPhase.DISABLE_CULLING).depthTest(RenderPhase.ALWAYS_DEPTH_TEST)
            .writeMaskState(RenderPhase.COLOR_MASK).build(false));
    private static final int CYAN = 0xff40dcff, GOLD = 0xffffcb58, RED = 0xffff7b60, AIM = 0xffe0e0e0;
    private static final int AREA_GUIDE = 0xff6596d5, WALL_GUIDE = 0xffecc2ff, DOOR_GUIDE = 0xff62e89b;
    private static FloorPlanSelection active;

    private final FloorPlanScreen editor;
    private final ClientWorld world;
    private final Mode mode;
    private final Area guideArea;
    private final double guideY;
    private BlockPos start, end;
    private String rejection;

    private FloorPlanSelection(FloorPlanScreen editor, ClientWorld world, Mode mode, int playerY) {
        this.editor = editor;
        this.world = world;
        this.mode = mode;
        guideArea = mode == Mode.REGION ? null : editor.selectedArea();
        if (guideArea == null) guideY = 0;
        else {
            // Saved walls and doors have no Y coordinate; project them onto a reference plane within the area.
            int low = guideArea.boxes().stream().mapToInt(Box::y1).min().orElse(playerY);
            int high = guideArea.boxes().stream().mapToInt(Box::y2).max().orElse(playerY);
            guideY = Math.clamp(playerY, low, high) + 0.5;
        }
    }

    static void register() {
        WorldRenderEvents.LAST.register(context -> {
            var selection = active;
            var client = MinecraftClient.getInstance();
            if (selection != null && selection.validIn(client) && client.currentScreen == null) selection.render(client, context);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var selection = active;
            if (selection != null && !selection.validIn(client)) active = null;
        });
    }

    static void begin(MinecraftClient client, FloorPlanScreen editor, Mode mode) {
        if (client.player == null || !editor.canPickIn(client, mode)) return;
        active = new FloorPlanSelection(editor, client.world, mode, client.player.getBlockY());
        client.setScreen(null);
    }

    private boolean validIn(MinecraftClient client) {
        return client.world == world && client.player != null && !client.player.isDead() && editor.canPickIn(client, mode);
    }

    static boolean activeIn(MinecraftClient client) {
        return active != null && active.validIn(client) && client.currentScreen == null;
    }

    public static boolean handleMouse(MinecraftClient client, int button) {
        if (!activeIn(client) || !client.mouse.isCursorLocked()) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            active.start = null;
            active.end = null;
            active.rejection = null;
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) active.pickOrConfirm(client);
        else return false;
        return true;
    }

    public static boolean cancel(MinecraftClient client) {
        if (!activeIn(client)) return false;
        FloorPlanScreen editor = active.editor;
        active = null;
        client.setScreen(editor);
        return true;
    }

    private void pickOrConfirm(MinecraftClient client) {
        if (end != null) {
            rejection = mode == Mode.REGION ? editor.addRegion(fromBlocks(start, end))
                : editor.addElement(mode, new Line(toPoint(start), toPoint(end)));
            if (rejection == null) cancel(client);
            return;
        }
        BlockPos target = target(client, client.getRenderTickCounter().getTickDelta(true));
        if (target == null) {
            client.player.sendMessage(text("pick_out_of_height"), true);
            return;
        }
        if (start == null) start = target;
        else end = target;
    }

    private BlockPos target(MinecraftClient client, float tickDelta) {
        var cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) cameraEntity = client.player;
        // Use the block raycast directly so an entity under the crosshair does not hide the target.
        HitResult hit = cameraEntity.raycast(client.player.getBlockInteractionRange(), tickDelta, false);
        boolean blockHit = hit.getType() == HitResult.Type.BLOCK;
        Vec3d pos = hit.getPos();
        BlockPos block = blockHit ? ((BlockHitResult) hit).getBlockPos() : BlockPos.ofFloored(pos);
        if (world.isOutOfHeightLimit(block)) return null;
        if (mode == Mode.REGION) return block;
        // Lines lie on the integer grid, including the high X/Z edges of the selected region.
        return new BlockPos((int) Math.round(pos.x), block.getY(), (int) Math.round(pos.z));
    }

    private static Point toPoint(BlockPos pos) { return new Point(pos.getX(), pos.getZ()); }

    // The two targeted blocks are both inside the cuboid: X/Z are exclusive at the top, Y inclusive.
    private static Box fromBlocks(BlockPos a, BlockPos b) {
        return new Box(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()) + 1);
    }

    static Text prompt(MinecraftClient client) {
        if (!activeIn(client)) return null;
        if (active.rejection != null) return text("pick_reselect", text(active.rejection));
        if (active.end != null) return text(switch (active.mode) {
            case REGION -> "pick_confirm";
            case WALL -> "pick_confirm_wall";
            case DOOR -> "pick_confirm_door";
        });
        return text(active.start != null ? "pick_end" : active.mode == Mode.REGION ? "pick_start" : "pick_line_start");
    }

    private static Text text(String key, Object... args) { return Text.translatable("gui.pocket_inspect.floor_plan." + key, args); }

    private void render(MinecraftClient client, WorldRenderContext context) {
        if (context.matrixStack() == null) return;
        if (guideArea != null) renderGuides(context);
        if (end != null) {
            int color = rejection == null ? CYAN : RED;
            if (mode == Mode.REGION) renderBox(context, fromBlocks(start, end), color);
            else renderLine(context, start, end, color);
            return;
        }
        if (start != null) renderTarget(context, start, GOLD);
        BlockPos target = target(client, context.tickCounter().getTickDelta(true));
        if (target != null && !target.equals(start)) renderTarget(context, target, AIM);
    }

    private void renderTarget(WorldRenderContext context, BlockPos target, int color) {
        if (mode == Mode.REGION) renderBox(context, fromBlocks(target, target), color);
        else renderLine(context, target, target, color);
    }

    private void renderGuides(WorldRenderContext context) {
        Vec3d camera = context.camera().getPos();
        MatrixStack.Entry matrix = context.matrixStack().peek();
        var buffer = Tessellator.getInstance().begin(DASHES.getDrawMode(), DASHES.getVertexFormat());
        for (Box box : guideArea.boxes()) boxEdges(buffer, matrix, camera, box, AREA_GUIDE, false);
        for (Line wall : guideArea.walls()) guideLine(buffer, matrix, camera, wall, guideY, WALL_GUIDE);
        // Slightly lift doors so they stay distinct when they lie along a wall.
        for (Line door : guideArea.doors()) guideLine(buffer, matrix, camera, door, guideY + 0.04, DOOR_GUIDE);
        DASHES.draw(buffer.end());
    }

    private static void guideLine(VertexConsumer buffer, MatrixStack.Entry matrix, Vec3d camera, Line line, double y, int color) {
        stroke(buffer, matrix, line.a().x() - camera.x, y - camera.y, line.a().z() - camera.z,
            line.b().x() - line.a().x(), 0, line.b().z() - line.a().z(), color, false);
    }

    private void renderLine(WorldRenderContext context, BlockPos a, BlockPos b, int color) {
        Vec3d camera = context.camera().getPos();
        double x = a.getX() - camera.x, z = a.getZ() - camera.z, y = guideY - camera.y;
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        MatrixStack.Entry matrix = context.matrixStack().peek();
        var buffer = Tessellator.getInstance().begin(DASHES.getDrawMode(), DASHES.getVertexFormat());
        stroke(buffer, matrix, x, y, z, dx, 0, dz, color, true);
        endpoint(buffer, matrix, x, y, z, color);
        if (dx != 0 || dz != 0) endpoint(buffer, matrix, x + dx, y, z + dz, color);
        DASHES.draw(buffer.end());
    }

    private static void endpoint(VertexConsumer buffer, MatrixStack.Entry matrix, double x, double y, double z, int color) {
        segment(buffer, matrix, x, y - 0.32, z, 0, 1, 0, 0.64, color);
        segment(buffer, matrix, x - 0.18, y, z, 1, 0, 0, 0.36, color);
        segment(buffer, matrix, x, y, z - 0.18, 0, 0, 1, 0.36, color);
    }

    private static void renderBox(WorldRenderContext context, Box box, int color) {
        var buffer = Tessellator.getInstance().begin(DASHES.getDrawMode(), DASHES.getVertexFormat());
        boxEdges(buffer, context.matrixStack().peek(), context.camera().getPos(), box, color, true);
        DASHES.draw(buffer.end());
    }

    private static void boxEdges(VertexConsumer buffer, MatrixStack.Entry matrix, Vec3d camera, Box box, int color, boolean dashed) {
        double epsilon = dashed ? 0.003 : 0;
        double x1 = box.x1() - camera.x - epsilon, x2 = box.x2() - camera.x + epsilon;
        double y1 = box.y1() - camera.y - epsilon, y2 = box.y2() + 1.0 - camera.y + epsilon;
        double z1 = box.z1() - camera.z - epsilon, z2 = box.z2() - camera.z + epsilon;
        for (double y : new double[]{y1, y2}) {
            stroke(buffer, matrix, x1, y, z1, x2 - x1, 0, 0, color, dashed);
            stroke(buffer, matrix, x1, y, z2, x2 - x1, 0, 0, color, dashed);
            stroke(buffer, matrix, x1, y, z1, 0, 0, z2 - z1, color, dashed);
            stroke(buffer, matrix, x2, y, z1, 0, 0, z2 - z1, color, dashed);
        }
        for (double x : new double[]{x1, x2}) for (double z : new double[]{z1, z2}) {
            stroke(buffer, matrix, x, y1, z, 0, y2 - y1, 0, color, dashed);
        }
    }

    private static void stroke(VertexConsumer buffer, MatrixStack.Entry matrix, double x, double y, double z,
                               double dx, double dy, double dz, int color, boolean dashed) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length == 0) return;
        float nx = (float) (dx / length), ny = (float) (dy / length), nz = (float) (dz / length);
        if (!dashed) {
            segment(buffer, matrix, x, y, z, nx, ny, nz, length, color);
            return;
        }
        double step = Math.max(0.625, length / 512);
        for (double d = 0; d < length; d += step) {
            segment(buffer, matrix, x + nx * d, y + ny * d, z + nz * d,
                nx, ny, nz, Math.min(length - d, step * 0.56), color);
        }
    }

    private static void segment(VertexConsumer buffer, MatrixStack.Entry matrix, double x, double y, double z,
                                float nx, float ny, float nz, double length, int color) {
        buffer.vertex(matrix, (float) x, (float) y, (float) z).color(color).normal(matrix, nx, ny, nz);
        buffer.vertex(matrix, (float) (x + nx * length), (float) (y + ny * length), (float) (z + nz * length))
            .color(color).normal(matrix, nx, ny, nz);
    }
}
