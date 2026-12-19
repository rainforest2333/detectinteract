package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.floorplan.FloorPlan.MAX_NAME;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

final class FloorPlanGroupNameScreen extends Screen {
    private final FloorPlanScreen parent;
    private final boolean create;
    private String value;
    private String problem;
    private ButtonWidget save;
    private int left, top, contentWidth;

    FloorPlanGroupNameScreen(FloorPlanScreen parent, boolean create, String value) {
        super(text(create ? "new_group" : "rename_group"));
        this.parent = parent;
        this.create = create;
        this.value = value;
    }

    @Override protected void init() {
        contentWidth = Math.min(210, width - 28);
        left = (width - contentWidth) / 2;
        top = (height - 96) / 2;
        TextFieldWidget field = new TextFieldWidget(textRenderer, left, top + 19, contentWidth, 20, text("group_name"));
        field.setMaxLength(MAX_NAME);
        field.setPlaceholder(text("group_name"));
        field.setText(value);
        addDrawableChild(field);
        int half = (contentWidth - 4) / 2;
        save = addDrawableChild(ButtonWidget.builder(text(create ? "create_group" : "rename"), b -> submit())
            .dimensions(left, top + 68, half, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), b -> close())
            .dimensions(left + half + 4, top + 68, contentWidth - half - 4, 20).build());
        field.setChangedListener(this::updateValue);
        updateValue(value);
        setInitialFocus(field);
    }

    private void updateValue(String input) {
        value = input;
        problem = parent.groupNameProblem(input.strip(), create);
        save.active = problem == null;
    }

    private void submit() {
        if (!save.active) return;
        client.setScreen(parent);
        parent.saveGroupName(value.strip(), create);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && save.active) { submit(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {}

    @Override public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xff000000);
        g.fill(left - 8, top - 8, left + contentWidth + 8, top + 96, 0xff192d3d);
        g.drawCenteredTextWithShadow(textRenderer, getTitle(), width / 2, top, 0xffe9f2f8);
        if (problem != null && !value.isEmpty()) {
            g.drawTextWrapped(textRenderer, text(problem), left, top + 44, contentWidth, 0xffffad82);
        }
        super.render(g, mouseX, mouseY, delta);
    }

    private static Text text(String key) { return Text.translatable("gui.pocket_inspect.floor_plan." + key); }
}
