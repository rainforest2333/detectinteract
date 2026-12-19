package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.*;
import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlanPackets.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import cn.blockforge.generated.pocketinspect.floorplan.FloorPlan;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanCatalog;
import cn.blockforge.generated.pocketinspect.floorplan.FloorPlanCatalog.Group;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

final class FloorPlanScreen extends Screen {
    private static final int BACK = 0xff101e2b, PANEL = 0xff192d3d, ACCENT = 0xff81c9ed, LIGHT = 0xffe9f2f8, DIM = 0xffa9bfcd;
    enum Mode { REGION, WALL, DOOR }

    private final UUID session = UUID.randomUUID();
    private final boolean requestedEdit;
    private final FloorPlanMap map = new FloorPlanMap();
    private record Edit(FloorPlanCatalog catalog, int group) {}

    private final Deque<Edit> undo = new ArrayDeque<>();
    private FloorPlanCatalog published = FloorPlanCatalog.EMPTY, draft = FloorPlanCatalog.EMPTY;
    private Identifier dimension;
    private long revision = -1;
    private int viewedGroup = -2, group = -1, selected = -1, tick, waiting;
    private Line selectedLine;
    private Mode mode = Mode.REGION;
    private boolean editing, loaded, loadingEditor, merging, publishPending, outdated, dragging;
    private Text status = Text.empty();
    private boolean bad;
    private String nameValue = "";
    private TextFieldWidget name;
    private ButtonWidget add, merge, rename, remove, undoButton, publish, reload, previousArea, nextArea;
    private ButtonWidget previousGroup, nextGroup, groupButton, newGroup;
    private int side, sideWidth;

    FloorPlanScreen(boolean edit) {
        super(text("title"));
        requestedEdit = edit;
    }

    @Override protected void init() {
        if (dimension == null && client.world != null) {
            dimension = client.world.getRegistryKey().getValue();
            loadingEditor = requestedEdit;
            query(loadingEditor);
        }
        map.viewport(8, 33, editing ? sideStart() - 5 : width - 8, height - 27);
        fit();
        button("×", width - 27, 6, 20, "close", this::close);
        if (!editing) return;
        side = sideStart();
        sideWidth = width - side - 8;
        previousGroup = button("‹", side, 33, 16, "previous_group", () -> cycleGroup(-1));
        groupButton = button(groupCaption(), side + 18, 33, sideWidth - 56, "rename_group", () -> openGroupName(false));
        nextGroup = button("›", side + sideWidth - 36, 33, 16, "next_group", () -> cycleGroup(1));
        newGroup = button("+", side + sideWidth - 18, 33, 18, "new_group", () -> openGroupName(true));
        int step = height >= 192 ? 22 : 19;
        int third = (sideWidth - 4) / 3;
        for (int i = 0; i < Mode.values().length; i++) {
            Mode next = Mode.values()[i];
            ButtonWidget b = button(text(next.name().toLowerCase(java.util.Locale.ROOT)), side + i * (third + 2), 33 + step,
                i == 2 ? sideWidth - 2 * (third + 2) : third, null, () -> setMode(next));
            b.active = group >= 0 && next != mode;
        }
        int actionsY = 33 + 3 * step;
        add = button(text("pick_region"), side, 33 + 2 * step, sideWidth, null,
            () -> FloorPlanSelection.begin(client, this, mode));
        int half = (sideWidth - 3) / 2;
        merge = button(text("merge"), side, actionsY, sideWidth, "merge_tip", this::beginMerge);
        name = new TextFieldWidget(textRenderer, side, actionsY + step, sideWidth - 45, 18, text("name"));
        name.setMaxLength(MAX_NAME);
        name.setPlaceholder(text("name"));
        name.setText(nameValue);
        name.setChangedListener(s -> nameValue = s);
        addDrawableChild(name);
        rename = button(text("rename"), side + sideWidth - 42, actionsY + step, 42, null, this::rename);
        undoButton = button(text("undo"), side, actionsY + 2 * step, half, null, this::undo);
        remove = button(text("remove"), side + half + 3, actionsY + 2 * step, sideWidth - half - 3, "remove_tip", this::remove);
        publish = button(text("publish"), side, height - 25, sideWidth, "publish_tip", this::publish);
        reload = button(text("reload"), width - 101, 6, 70, null, this::confirmReload);
        previousArea = button("‹", width - 145, 6, 18, "previous_area", () -> cycleArea(-1));
        nextArea = button("›", width - 123, 6, 18, "next_area", () -> cycleArea(1));
        updateButtons();
    }

    private int sideStart() { return width - 8 - Math.min(202, Math.max(132, width * 38 / 100)); }

    private ButtonWidget button(String label, int x, int y, int w, String tooltip, Runnable action) {
        return button(Text.literal(label), x, y, w, tooltip, action);
    }

    private ButtonWidget button(Text label, int x, int y, int w, String tooltip, Runnable action) {
        var builder = ButtonWidget.builder(label, b -> action.run()).dimensions(x, y, w, 18);
        if (tooltip != null) builder.tooltip(Tooltip.of(text(tooltip)));
        return addDrawableChild(builder.build());
    }

    private void rebuild() {
        clearChildren();
        setFocused(null);
        init();
    }

    private void setMode(Mode next) {
        mode = next;
        merging = false;
        selectedLine = null;
        say("", false);
        rebuild();
    }

    private void query(boolean edit) {
        if (dimension != null && ClientPlayNetworking.canSend(Query.ID)) {
            ClientPlayNetworking.send(new Query(session, edit, dimension, revision, viewedGroup));
        }
    }

    @Override public void tick() {
        if (client.world == null || !client.world.getRegistryKey().getValue().equals(dimension)) {
            client.setScreen(null);
            return;
        }
        tick++;
        if (tick % 8 == 0 && (!editing || loadingEditor)) query(loadingEditor);
        if (publishPending && --waiting <= 0) {
            publishPending = false;
            say("timeout", true);
            updateButtons();
        }
    }

    void receive(Snapshot response) {
        if (!session.equals(response.session()) || !response.dimension().equals(dimension)) return;
        if (response.published()) {
            publishPending = false;
            if (response.error().isEmpty()) {
                revision = response.revision();
                published = response.catalog();
                say("published", false);
            } else {
                outdated = response.error().equals("outdated");
                say(response.error(), true);
            }
            updateButtons();
            return;
        }
        if (response.edit()) {
            if (!loadingEditor || response.catalog() == null) return;
            editing = loaded = true;
            loadingEditor = outdated = false;
            revision = response.revision();
            published = draft = response.catalog();
            undo.clear();
            say("", false);
            selectGroup(response.group() >= 0 ? response.group() : draft.groups().isEmpty() ? -1 : 0);
            return;
        }
        if (editing) {
            if (loadingEditor) {
                loadingEditor = false;
                say(response.error().isEmpty() ? "not_admin" : response.error(), true);
            }
            return;
        }
        loadingEditor = false;
        if (!response.error().isEmpty()) say(response.error(), true);
        loaded = true;
        if (response.catalog() != null) {
            boolean refit = viewedGroup != response.group() || !published.equals(response.catalog());
            published = response.catalog();
            if (refit) fit();
        }
        revision = response.revision();
        viewedGroup = response.group();
    }

    private Group currentGroup() { return group < 0 ? null : draft.groups().get(group); }
    private Group visibleGroup() { return published.groups().isEmpty() ? null : published.groups().getFirst(); }
    private FloorPlan editPlan() { return group < 0 ? EMPTY : currentGroup().plan(); }
    private FloorPlan viewPlan() {
        Group visible = visibleGroup();
        return visible == null ? EMPTY : visible.plan();
    }

    private Text groupCaption() {
        Group active = currentGroup();
        if (active == null) return text("no_group");
        String prefix = (group + 1) + "/" + draft.groups().size() + " · ";
        return Text.literal(textRenderer.trimToWidth(prefix + active.name(), sideWidth - 64));
    }

    private void selectGroup(int index) {
        group = index;
        selected = -1;
        selectedLine = null;
        nameValue = "";
        merging = dragging = false;
        mode = Mode.REGION;
        rebuild();
    }

    private void cycleGroup(int step) {
        if (draft.groups().size() < 2 || publishPending || loadingEditor) return;
        say("", false);
        selectGroup(Math.floorMod(group + step, draft.groups().size()));
    }

    private void openGroupName(boolean create) {
        if (publishPending || loadingEditor || (create ? draft.groups().size() >= FloorPlanCatalog.MAX_GROUPS : group < 0)) return;
        client.setScreen(new FloorPlanGroupNameScreen(this, create, create ? "" : currentGroup().name()));
    }

    String groupNameProblem(String value, boolean create) { return draft.nameProblem(value, create ? -1 : group); }

    void saveGroupName(String value, boolean create) {
        if (groupNameProblem(value, create) != null || publishPending || loadingEditor) return;
        List<Group> groups = new ArrayList<>(draft.groups());
        int index = create ? groups.size() : group;
        if (create) {
            if (index >= FloorPlanCatalog.MAX_GROUPS) return;
            groups.add(new Group(value, EMPTY));
        } else groups.set(index, new Group(value, editPlan()));
        remember(new FloorPlanCatalog(groups));
        selectGroup(index);
        say("changed", false);
    }

    private void updateButtons() {
        if (!editing || add == null) return;
        boolean groupsEditable = !publishPending && !loadingEditor;
        previousGroup.active = nextGroup.active = groupsEditable && draft.groups().size() > 1;
        groupButton.active = groupsEditable && group >= 0;
        if (group >= 0) groupButton.setTooltip(Tooltip.of(text("rename_group_tip", currentGroup().name())));
        newGroup.active = groupsEditable && draft.groups().size() < FloorPlanCatalog.MAX_GROUPS;
        boolean hasSelection = selected >= 0 && selected < editPlan().areas().size();
        add.active = canPickIn(client, mode);
        merge.active = !publishPending && hasSelection && editPlan().areas().size() > 1;
        merge.setMessage(text(merging ? "cancel" : "merge"));
        rename.active = !publishPending && hasSelection && !merging;
        remove.active = !publishPending && hasSelection && !merging;
        name.setEditable(!publishPending && hasSelection && !merging);
        undoButton.active = groupsEditable && !undo.isEmpty();
        publish.active = groupsEditable && !outdated && dirty();
        reload.visible = outdated;
        reload.active = outdated && !loadingEditor;
        previousArea.active = nextArea.active = !publishPending && !merging && !editPlan().areas().isEmpty();
    }

    private void cycleArea(int step) {
        if (editPlan().areas().isEmpty()) return;
        int index = selected < 0 ? (step < 0 ? editPlan().areas().size() - 1 : 0) : Math.floorMod(selected + step, editPlan().areas().size());
        select(index);
        map.fit(List.of(editPlan().areas().get(index)), 0, 0);
    }

    private boolean dirty() { return !draft.equals(published); }

    private void say(String key, boolean error) { status = key.isEmpty() ? Text.empty() : text(key); bad = error; }

    private void select(int index) {
        selected = index;
        selectedLine = null;
        nameValue = index < 0 ? "" : editPlan().areas().get(index).name();
        if (name != null) name.setText(nameValue);
        updateButtons();
    }

    Area selectedArea() {
        var areas = editPlan().areas();
        return selected >= 0 && selected < areas.size() ? areas.get(selected) : null;
    }

    boolean canPickIn(MinecraftClient client, Mode targetMode) {
        return editing && group >= 0 && mode == targetMode && !publishPending && !loadingEditor && !merging && client.world != null
            && client.world.getRegistryKey().getValue().equals(dimension)
            && (mode == Mode.REGION || selectedArea() != null);
    }

    String addRegion(Box box) {
        List<Area> next = new ArrayList<>(editPlan().areas());
        next.add(new Area("", List.of(box), List.of(), List.of()));
        String problem = applyChange(next, next.size() - 1);
        if (problem == null) fit();
        return problem;
    }

    String addElement(Mode targetMode, Line line) {
        if (selected < 0 || selected >= editPlan().areas().size()) return "select_area";
        if (!line.valid()) return targetMode == Mode.WALL ? "invalid_wall" : "invalid_door";
        List<Area> next = new ArrayList<>(editPlan().areas());
        Area target = next.get(selected);
        List<Line> walls = new ArrayList<>(target.walls()), doors = new ArrayList<>(target.doors());
        List<Line> lines = targetMode == Mode.WALL ? walls : doors;
        if (lines.stream().anyMatch(line::sameLine)) return "duplicate";
        lines.add(line);
        next.set(selected, target.withLines(walls, doors));
        String problem = applyChange(next, selected);
        if (problem == null) selectedLine = line;
        return problem;
    }

    private boolean change(List<Area> areas, int index) {
        String problem = applyChange(areas, index);
        if (problem != null) say(problem, true);
        return problem == null;
    }

    private String applyChange(List<Area> areas, int index) {
        List<Group> groups = new ArrayList<>(draft.groups());
        groups.set(group, new Group(currentGroup().name(), new FloorPlan(areas)));
        FloorPlanCatalog next = new FloorPlanCatalog(groups);
        String problem = next.problem();
        if (problem != null) return problem;
        remember(next);
        select(index);
        say("changed", false);
        return null;
    }

    private void remember(FloorPlanCatalog next) {
        if (next.equals(draft)) return;
        undo.push(new Edit(draft, group));
        if (undo.size() > 32) undo.removeLast();
        draft = next;
    }

    private void beginMerge() {
        merging = !merging;
        selectedLine = null;
        say(merging ? "merge_tip" : "", false);
        updateButtons();
    }

    private void mergeWith(int other) {
        if (other == selected || other < 0 || selected < 0) return;
        List<Area> next = new ArrayList<>(editPlan().areas());
        Area a = next.get(selected), b = next.get(other);
        if (!a.adjacent(b)) { say("not_adjacent", true); return; }
        List<Box> boxes = new ArrayList<>(a.boxes()); boxes.addAll(b.boxes());
        List<Line> walls = new ArrayList<>(a.walls()); walls.addAll(b.walls());
        List<Line> doors = new ArrayList<>(a.doors());
        for (Line l : b.doors()) if (doors.stream().noneMatch(l::sameLine)) doors.add(l);
        Area joined = new Area(a.name().isBlank() ? b.name() : a.name(), boxes, walls, List.of());
        // A former outside edge can become an inside seam; keep its door by retaining its supporting stroke.
        List<Line> boundary = joined.outline();
        for (Line l : doors) {
            if (!joined.supportsDoor(l, boundary)) {
                walls.add(l);
                joined = joined.withLines(walls, List.of());
            }
        }
        next.set(selected, joined.withLines(walls, doors));
        next.remove(other);
        if (change(next, other < selected ? selected - 1 : selected)) { merging = false; updateButtons(); }
    }

    private void rename() {
        if (selected < 0) return;
        List<Area> next = new ArrayList<>(editPlan().areas());
        next.set(selected, next.get(selected).renamed(nameValue.strip()));
        change(next, selected);
    }

    private void remove() {
        if (selected < 0) return;
        List<Area> next = new ArrayList<>(editPlan().areas());
        if (selectedLine == null) {
            next.remove(selected);
            if (change(next, -1)) fit();
            return;
        }
        Area a = next.get(selected);
        List<Line> walls = new ArrayList<>(a.walls()), doors = new ArrayList<>(a.doors());
        if (!doors.remove(selectedLine)) walls.remove(selectedLine);
        Area base = a.withLines(walls, List.of());
        List<Line> outline = base.outline();
        doors.removeIf(l -> !base.supportsDoor(l, outline));
        next.set(selected, base.withLines(walls, doors));
        change(next, selected);
    }

    private void undo() {
        if (undo.isEmpty()) return;
        Edit previous = undo.pop();
        draft = previous.catalog();
        selectGroup(previous.group());
        say("undone", false);
    }

    private void publish() {
        if (!dirty() || publishPending || outdated || !ClientPlayNetworking.canSend(Publish.ID)) return;
        ClientPlayNetworking.send(new Publish(session, dimension, revision, draft));
        publishPending = true;
        waiting = 100;
        say("publishing", false);
        updateButtons();
    }

    private void confirmReload() {
        client.setScreen(new ConfirmScreen(yes -> {
            client.setScreen(this);
            if (yes) {
                loadingEditor = true;
                say("loading", false);
                query(true);
                updateButtons();
            }
        }, text("reload"), text("discard")));
    }

    @Override public void close() {
        if (editing && dirty() && !publishPending) client.setScreen(new ConfirmScreen(yes ->
            client.setScreen(yes ? null : this), text("close"), text("discard")));
        else if (!publishPending) super.close();
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {}

    @Override public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        var player = client.player;
        Group visible = visibleGroup();
        boolean inside = player != null && visible != null && visible.plan().at(player.getX(), player.getY(), player.getZ()) >= 0;
        boolean hasMap = editing && group >= 0 || !editing && inside;
        g.fill(0, 0, width, height, 0xff000000);
        if (editing || hasMap) g.fill(0, 0, width, 29, PANEL);
        if (editing) g.fill(side - 4, 29, width, height, BACK);
        Text title = editing ? text("editor") : inside ? text("group_title", visible.name()) : text("title");
        label(g, title, 9, 11, width - (editing ? 157 : 39), LIGHT);
        if (hasMap) {
            double x = Double.NaN, z = Double.NaN;
            float yaw = 0;
            if (player != null) {
                x = player.getX(); z = player.getZ(); yaw = player.getYaw();
            }
            map.drawPreview(g, textRenderer, (editing ? editPlan() : viewPlan()).areas(), editing ? selected : -1,
                x, z, yaw, selectedLine);
        } else {
            int center = editing ? side / 2 : width / 2;
            g.drawCenteredTextWithShadow(textRenderer, text(editing ? "create_group_hint" : loaded ? "no_map" : "loading"),
                center, height / 2 - 4, LIGHT);
        }
        int selectedY = 170;
        if (editing && selectedY + textRenderer.fontHeight < height - 27) {
            label(g, selected < 0 ? text("select_area") : text("selected", selected + 1), side, selectedY, sideWidth, ACCENT);
        }
        int footerWidth = editing ? side - 12 : width - 16;
        if (!status.getString().isEmpty() && footerWidth > 0) {
            g.enableScissor(8, height - 23, 8 + footerWidth, height - 2);
            g.drawTextWrapped(textRenderer, status, 8, height - 23, footerWidth, bad ? 0xffffad82 : DIM);
            g.disableScissor();
        }
        super.render(g, mouseX, mouseY, delta);
    }

    private void label(DrawContext g, Text text, int x, int y, int max, int color) {
        if (max > 0) g.drawText(textRenderer, textRenderer.trimToWidth(text.getString(), max), x, y, color, false);
    }

    private void fit() {
        map.fit((editing ? editPlan() : viewPlan()).areas(),
            client.player == null ? 0 : client.player.getX(), client.player == null ? 0 : client.player.getZ());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (!map.inside(x, y) || (editing ? group < 0 : viewPlan().areas().isEmpty())) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) { dragging = true; return true; }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !editing || publishPending) return false;
        int clicked = areaAt(map.worldX(x), map.worldZ(y));
        if (merging) { mergeWith(clicked); return true; }
        // Prefer a close wall/door in the clicked area, then in the already selected area at an outside edge.
        int linesIn = clicked >= 0 ? clicked : selected;
        Line hit = linesIn < 0 ? null : lineAt(editPlan().areas().get(linesIn), x, y);
        select(hit == null ? clicked : linesIn);
        selectedLine = hit;
        say("", false);
        if (clicked >= 0 && hit == null && name != null) { setFocused(name); name.setCursorToEnd(false); }
        return true;
    }

    private int areaAt(double x, double z) {
        if (selected >= 0 && editPlan().areas().get(selected).onPlan(x, z) && !merging) return selected;
        if (client.player != null) {
            int current = draft.at(x, client.player.getY(), z);
            if (current >= 0) return current;
        }
        for (int i = editPlan().areas().size() - 1; i >= 0; i--) if (editPlan().areas().get(i).onPlan(x, z)) return i;
        return -1;
    }

    private Line lineAt(Area a, double x, double y) {
        Line closest = null;
        double distance = 6;
        List<Line> lines = new ArrayList<>(a.doors()); lines.addAll(a.walls());
        for (Line l : lines) {
            double d = map.distance(l, x, y);
            if (d < distance) { distance = d; closest = l; }
        }
        return closest;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging && (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE)) {
            map.pan(dx, dy);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (dragging) { dragging = false; return true; }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (map.inside(x, y) && (editing ? group >= 0 : !viewPlan().areas().isEmpty())) { map.zoom(x, y, vertical); return true; }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (editing && !publishPending && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)
            && getFocused() == name && rename.active) { rename(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    private static Text text(String key, Object... args) { return Text.translatable("gui.pocket_inspect.floor_plan." + key, args); }
}
