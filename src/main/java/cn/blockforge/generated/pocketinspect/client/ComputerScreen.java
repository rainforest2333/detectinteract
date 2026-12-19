package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Desktop;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Entry;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import cn.blockforge.generated.pocketinspect.computer.ComputerHandler;
import cn.blockforge.generated.pocketinspect.computer.ComputerPackets.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

public final class ComputerScreen extends HandledScreen<ComputerHandler> {
    private static final String PREFIX = "gui.pocket_inspect.computer.";
    private static final int WINDOW_TEXT = 0xFF202B38;
    private static final int WINDOW_MUTED = 0xFF586578;
    private static final int WINDOW_BLUE = 0xFF0067C0;
    private static final int WINDOW_ERROR = 0xFFC42B1C;
    private static final int WINDOW_BAR = 22;
    private static final int WINDOW_BUTTON = 18;
    private static final Identifier WALLPAPER = Identifier.of(DimdMod.MOD_ID, "textures/gui/computer_wallpaper.png");
    private static final int WALLPAPER_WIDTH = 800, WALLPAPER_HEIGHT = 500;
    private static final int ICON_ROW = 34;
    private static final int MENU_PADDING = 4, MENU_ROW_HEIGHT = 18, MENU_SEPARATOR = 5;
    private static final int MENU_HEIGHT = MENU_PADDING * 2 + MENU_ROW_HEIGHT * 3 + MENU_SEPARATOR;
    private static final int MENU_SCREEN_INSET = 4;
    private static final int SAVE_WIDTH = 46;
    private static final int IMPORT_LIMIT = 16;
    private int windowLeft, windowTop, windowWidth, windowHeight;
    private boolean panning;
    private Desktop desktop;
    private List<Entry> files = List.of();
    private UUID folder = ComputerFiles.ROOT;
    private UUID selected;
    private long lastClick;
    private int scroll;
    private Menu menu;
    private Action prompt;
    private UUID promptTarget;
    private int promptOffsetX, promptOffsetY;
    private int grabX, grabY;
    private boolean draggingPrompt;
    private int nameDragAnchor = -1;
    private DialogFocus dialogFocus = DialogFocus.FIELD;
    private final StringBuilder pin = new StringBuilder(8);
    private Text promptError;
    private TextFieldWidget name;
    private Text notice = Text.empty();
    private long noticeUntil;
    private Entry opened;
    private ByteArrayOutputStream incoming;
    private byte[] openedBytes;
    private boolean saving;
    private int downloadRequest;
    private ComputerMedia media;
    private float zoom = 1;
    private double panX, panY;
    private boolean seeking;
    private double seekFraction;
    private boolean reading;
    private byte[] upload;
    private int sent;
    private boolean ready;
    private long transferAt;
    private final ArrayDeque<LocalFile> queued = new ArrayDeque<>();

    public ComputerScreen(ComputerHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        desktop = handler.opening();
        refreshFiles();
        if (desktop.locked()) prompt = Action.UNLOCK;
    }

    static Text text(String key, Object... args) { return Text.translatable(PREFIX + key, args); }
    private int windowRight() { return windowLeft + windowWidth; }
    private int windowBottom() { return windowTop + windowHeight; }
    private int taskbarTop() { return windowBottom() - 24; }
    private int workBottom() { return taskbarTop() - 19; }
    private int viewerLeft() { return windowLeft + Math.max(75, windowWidth / 3); }
    private int viewerRight() { return windowRight() - 7; }
    private int viewerTop() { return windowTop + 28; }
    private int viewerBottom() { return workBottom() - 33; }
    private int saveLeft() { return viewerRight() - 23 - SAVE_WIDTH; }
    private int chromeY() { return windowTop + 7; }
    private int gridLeft() { return windowLeft + 7; }
    private int gridTop() { return windowTop + 29; }
    private int gridRight() { return opened == null ? windowRight() - 7 : viewerLeft() - 5; }
    private int gridRows() { return Math.max(1, (workBottom() - gridTop()) / ICON_ROW); }
    private int gridColumns() { return Math.max(1, (gridRight() - gridLeft()) / 52); }
    private int cellWidth() { return Math.max(1, Math.min(74, (gridRight() - gridLeft()) / gridColumns())); }
    private int maxScroll() { return Math.max(0, Math.ceilDiv(files.size(), gridRows()) - gridColumns()); }
    private void clampScroll() { scroll = Math.clamp(scroll, 0, maxScroll()); }

    @Override protected void init() {
        int availableHeight = height - Math.max(16, height / 7);
        backgroundWidth = windowWidth = Math.min(680, Math.min(width - Math.max(16, width / 7), availableHeight * 9 / 5));
        backgroundHeight = windowHeight = Math.min(availableHeight, Math.max(180, windowWidth * 5 / 8));
        windowLeft = (width - windowWidth) / 2;
        windowTop = (height - windowHeight) / 2;
        super.init();
        menu = null;
        clampScroll();
        if (media != null && !media.video() && media.width() > 0) clampPan();
        String draft = name == null ? null : name.getText();
        int cursor = name == null ? 0 : name.getCursor();
        // Preserve the draft when the game changes GUI scale or resizes the screen.
        setupName(draft == null ? "" : draft);
        if (name != null && draft != null) name.setCursor(cursor, false);
    }

    private void setupName(String initial) {
        setFocused(null);
        clearChildren();
        name = null;
        if (prompt != Action.FOLDER && prompt != Action.RENAME) return;
        FileDialog panel = new FileDialog(promptWindow());
        name = new TextFieldWidget(textRenderer, panel.formX() + 6, panel.fieldY() + 6,
            panel.formWidth() - 12, 10, text("name"));
        name.setDrawsBackground(false);
        name.setEditableColor(WINDOW_TEXT);
        name.setMaxLength(ComputerFiles.MAX_NAME);
        name.setText(initial);
        name.setChangedListener(value -> promptError = null);
        addDrawableChild(name);
        focusDialog(dialogFocus);
    }

    private void focusDialog(DialogFocus focus) {
        dialogFocus = focus;
        setFocused(focus == DialogFocus.FIELD ? name : null);
        if (name != null) name.setFocused(focus == DialogFocus.FIELD);
    }

    @Override protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        int right = windowRight(), bottom = windowBottom();
        context.fill(windowLeft - 3, windowTop - 3, right + 3, bottom + 3, 0xFF101720);
        context.drawBorder(windowLeft - 3, windowTop - 3, windowWidth + 6, windowHeight + 6, 0xFF506477);
        context.drawTexture(WALLPAPER, windowLeft, windowTop, windowWidth, windowHeight,
            0f, 0f, WALLPAPER_WIDTH, WALLPAPER_HEIGHT, WALLPAPER_WIDTH, WALLPAPER_HEIGHT);
        if (!desktop.locked()) {
            drawDesktop(context, prompt == null && menu == null ? mouseX : -1,
                prompt == null && menu == null ? mouseY : -1);
        }
        if (prompt != null) {
            context.fill(windowLeft, windowTop, right, bottom, 0x62050C1B);
            drawPrompt(context, mouseX, mouseY);
        } else if (menu != null) {
            drawMenu(context, mouseX, mouseY);
        }
    }

    @Override protected void drawForeground(DrawContext context, int mouseX, int mouseY) { }
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        if (media != null) media.tick();
        drawBackground(context, delta, mouseX, mouseY);
    }

    private void drawDesktop(DrawContext context, int mouseX, int mouseY) {
        Entry current = find(folder);
        int taskbar = taskbarTop();
        context.fill(windowLeft, taskbar, windowRight(), windowBottom(), 0xF5101D30);
        context.fill(windowLeft, taskbar, windowRight(), taskbar + 1, 0x998AB8EC);
        label(context, title, gridLeft(), taskbar + 8, 0xFFDDEEFF, windowWidth - 14);

        button(context, gridLeft(), chromeY(), 19, 17, Text.literal("<"), mouseX, mouseY, current != null);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(
            (current == null ? text("desktop") : Text.literal(current.name())).getString(),
            Math.max(0, gridRight() - gridLeft() - 28)), gridLeft() + 24, chromeY() + 5, 0xFFFFFFFF);
        drawFiles(context, mouseX, mouseY);
        if (opened != null) drawViewer(context, mouseX, mouseY);

        Text status = transferStatus();
        Entry hovered = fileAt(mouseX, mouseY);
        if (status == null && hovered != null && textRenderer.getWidth(hovered.name()) > cellWidth() - 8) {
            status = Text.literal(hovered.name());
        }
        if (status != null) {
            desktopPanel(context, gridLeft(), taskbar - 19, windowWidth - 14, 17, 0xED11233B);
            label(context, status, gridLeft() + 4, taskbar - 14, 0xFFDDEEFF, windowWidth - 22);
        }
    }

    private void drawFiles(DrawContext context, int mouseX, int mouseY) {
        int left = gridLeft(), top = gridTop(), rows = gridRows(), columns = gridColumns(), cell = cellWidth();
        context.enableScissor(left, top, gridRight(), workBottom());
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                int index = (scroll + column) * rows + row;
                if (index >= files.size()) break;
                Entry file = files.get(index);
                int x = left + column * cell, y = top + row * ICON_ROW;
                boolean chosen = file.id().equals(selected);
                if (chosen || hit(mouseX, mouseY, x, y, cell - 2, ICON_ROW - 2)) {
                    desktopPanel(context, x, y, cell - 2, ICON_ROW - 2, chosen ? 0x98274F82 : 0x7338618C);
                }
                drawIcon(context, file.kind(), x + (cell - 2) / 2 - 9, y + 3);
                String caption = textRenderer.trimToWidth(file.name(), cell - 8);
                if (!caption.equals(file.name())) caption = textRenderer.trimToWidth(file.name(), cell - 8 - textRenderer.getWidth("…")) + "…";
                centered(context, Text.literal(caption), x + (cell - 2) / 2, y + 22, 0xFFFFFFFF);
            }
        }
        if (files.isEmpty()) context.drawTextWithShadow(textRenderer, text("empty"), left + 3, top + 4, 0xFFE6F2FF);
        if (maxScroll() > 0) {
            int track = columns * cell - 2;
            int thumb = Math.max(8, track * columns / (columns + maxScroll()));
            int x = left + (track - thumb) * scroll / maxScroll();
            int y = workBottom() - 2;
            context.fill(left, y, left + track, y + 1, 0x8042668F);
            context.fill(x, y, x + thumb, y + 1, 0xFFDDEEFF);
        }
        context.disableScissor();
    }

    private void drawViewer(DrawContext context, int mouseX, int mouseY) {
        int left = viewerLeft(), right = viewerRight(), top = viewerTop(), bottom = viewerBottom();
        desktopPanel(context, left - 1, chromeY() - 2, right - left + 2, workBottom() - chromeY() + 2, 0xF2112036);
        int nameRight = openedBytes == null ? right - 23 : saveLeft() - 4;
        label(context, Text.literal(opened.name()), left + 4, chromeY() + 5, 0xFFE6F2FF, nameRight - left - 4);
        if (openedBytes != null) button(context, saveLeft(), chromeY(), SAVE_WIDTH, 17, text("save"), mouseX, mouseY, !saving);
        button(context, right - 19, chromeY(), 19, 17, Text.literal("×"), mouseX, mouseY);
        desktopPanel(context, left, top, right - left, bottom - top, 0xFF090F19);
        context.enableScissor(left + 1, top + 1, right - 1, bottom - 1);
        if (media != null && media.width() > 0) {
            double scale = media.video() ? fit(true) : fit(false) * zoom;
            double drawX = (left + right - media.width() * scale) * 0.5 + panX;
            double scaledHeight = media.height() * scale;
            double drawY = (media.video() || scaledHeight <= bottom - top ? (top + bottom - scaledHeight) * 0.5 : top + 2) + panY;
            media.draw(context, drawX, drawY, scale, left, top, right, bottom);
            context.disableScissor();
            if (media.video()) drawControls(context, mouseX, mouseY);
            else label(context, text("zoom_level", Math.round(scale * 100)), left + 4, bottom + 9, 0xFFDDEEFF, right - left - 8);
        } else {
            String key = media != null && media.failed() ? "media_error" : "loading";
            drawWrapped(context, text(key), left + 7, top + Math.max(4, (bottom - top - 27) / 2), right - left - 14, 0xFFDDEEFF);
            context.disableScissor();
        }
    }

    private static void desktopPanel(DrawContext context, int x, int y, int w, int h, int color) {
        if (w < 2 || h < 2) return;
        context.fill(x, y, x + w, y + h, color);
        context.drawBorder(x, y, w, h, 0xFF54749A);
    }

    private void drawControls(DrawContext context, int mouseX, int mouseY) {
        int left = viewerLeft(), x = left + 29, y = viewerBottom() + 6, w = viewerRight() - x;
        button(context, left, y, 24, 18, Text.literal(media.playing() ? "Ⅱ" : "▶"), mouseX, mouseY);
        context.fill(x, y + 5, x + w, y + 10, 0xFF294367);
        int filled = Math.clamp((int) (w * (seeking ? seekFraction : media.fraction())), 0, w);
        context.fill(x, y + 5, x + filled, y + 10, 0xFF70B6FF);
        int handle = Math.clamp(x + filled, x + 1, x + w - 1);
        context.fill(handle - 1, y + 3, handle + 1, y + 12, 0xFFDDEEFF);
        label(context, Text.literal(clock(media.position()) + " / " + clock(media.duration())), x, y + 15, 0xFFDDEEFF, w);
    }

    private static String clock(double seconds) {
        int total = (int) seconds;
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }

    private Text transferStatus() {
        if (saving) return text("saving");
        if (upload != null) return text("upload_progress", Math.round(sent * 100.0 / upload.length));
        if (incoming != null && opened != null) return text("download_progress", Math.round(incoming.size() * 100.0 / opened.size()));
        if (reading) return text("reading");
        return Util.getMeasuringTimeMs() < noticeUntil ? notice : null;
    }

    private boolean filePrompt() {
        return prompt == Action.FOLDER || prompt == Action.RENAME || prompt == Action.DELETE;
    }

    private PromptWindow promptWindow() {
        int w = Math.min(274, windowWidth - 12);
        int h = Math.min(filePrompt() ? 117 : 150, windowHeight - 8);
        int x = Math.clamp(windowLeft + (windowWidth - w) / 2 + promptOffsetX, windowLeft + 4, windowRight() - w - 4);
        int y = Math.clamp(windowTop + (windowHeight - h) / 2 + promptOffsetY, windowTop + 4, windowBottom() - h - 4);
        return new PromptWindow(x, y, w, h);
    }

    private void drawPrompt(DrawContext context, int mouseX, int mouseY) {
        PromptWindow panel = promptWindow();
        String titleKey = switch (prompt) {
            case FOLDER -> "new_folder";
            case RENAME -> "rename";
            case DELETE -> "delete";
            case UNLOCK -> "unlock";
            default -> "pin_settings";
        };
        drawPromptFrame(context, panel, text(titleKey), mouseX, mouseY);
        if (filePrompt()) drawFilePrompt(context, new FileDialog(panel));
        else drawPinPrompt(context, new PinSettingsLayout(panel), mouseX, mouseY);

        String confirmKey = switch (prompt) {
            case FOLDER -> "create";
            case RENAME -> "confirm";
            case DELETE -> "delete";
            case SET_PIN -> "save_pin_button";
            case CLEAR_PIN -> "remove_pin_button";
            default -> "confirm";
        };
        boolean safeDefault = prompt == Action.DELETE;
        windowsButton(context, panel.cancelX(), panel.buttonY(), panel.buttonWidth(), WINDOW_BUTTON,
            text("cancel"), mouseX, mouseY, safeDefault);
        windowsButton(context, panel.confirmX(), panel.buttonY(), panel.buttonWidth(), WINDOW_BUTTON,
            text(confirmKey), mouseX, mouseY, !safeDefault);
        if (filePrompt() && dialogFocus != DialogFocus.FIELD) {
            int x = dialogFocus == DialogFocus.CONFIRM ? panel.confirmX() : panel.cancelX();
            boolean primary = (dialogFocus == DialogFocus.CANCEL) == safeDefault;
            context.drawBorder(x + 2, panel.buttonY() + 2, panel.buttonWidth() - 4, WINDOW_BUTTON - 4,
                primary ? 0xFFBFDBFE : WINDOW_BLUE);
        }
    }

    private void drawPromptFrame(DrawContext context, PromptWindow panel, Text title, int mouseX, int mouseY) {
        int x = panel.x(), y = panel.y(), w = panel.width(), h = panel.height();
        roundedFill(context, x - 2, y + 2, w + 4, h + 2, 0x380B1422);
        roundedFill(context, x, y, w, h, 0xFFD1D6DE);
        roundedFill(context, x + 1, y + 1, w - 2, h - 2, 0xFFF8F9FB);
        roundedFill(context, x + 2, panel.footerY(), w - 4, h - (panel.footerY() - y) - 2, 0xFFF0F2F5);
        context.fill(x + 1, y + WINDOW_BAR - 1, x + w - 1, y + WINDOW_BAR, 0xFFE1E5EB);
        context.fill(x + 1, panel.footerY(), x + w - 1, panel.footerY() + 1, 0xFFE1E5EB);

        int iconX = panel.formX(), iconY = y + 6;
        if (filePrompt()) drawMenuIcon(context, prompt == Action.DELETE ? MenuItem.DELETE : MenuItem.NEW_FOLDER, iconX, iconY, WINDOW_BLUE);
        else {
            context.drawBorder(iconX + 2, iconY, 6, 6, WINDOW_BLUE);
            context.fill(iconX, iconY + 4, iconX + 10, iconY + 11, WINDOW_BLUE);
            context.fill(iconX + 4, iconY + 6, iconX + 6, iconY + 9, 0xFFFFFFFF);
        }
        label(context, title, iconX + 16, y + 7, 0xFF46556A, panel.closeX() - iconX - 20);
        boolean closeHovered = panel.overClose(mouseX, mouseY);
        if (closeHovered) roundedFill(context, panel.closeX(), y + 2, 24, WINDOW_BUTTON, WINDOW_ERROR);
        windowsLabel(context, Text.literal("×"), panel.closeX(), y + 2, 24, WINDOW_BUTTON, closeHovered ? 0xFFFFFFFF : WINDOW_TEXT);
    }

    private void drawFilePrompt(DrawContext context, FileDialog panel) {
        int x = panel.formX(), fieldY = panel.fieldY(), w = panel.formWidth();
        if (prompt == Action.DELETE) {
            Entry target = find(promptTarget);
            label(context, text("delete_question"), x, fieldY - 13, WINDOW_TEXT, w);
            label(context, target == null ? Text.empty() : Text.literal(target.name()), x, fieldY + 5, WINDOW_TEXT, w);
            label(context, promptError == null ? text("delete_permanent") : promptError, x, panel.statusY(),
                promptError == null ? WINDOW_MUTED : WINDOW_ERROR, w);
        } else {
            label(context, text("name"), x, fieldY - 13, WINDOW_TEXT, w);
            drawWindowsField(context, x, fieldY, w, FileDialog.FIELD_HEIGHT, dialogFocus == DialogFocus.FIELD);
            if (promptError != null) label(context, promptError, x, panel.statusY(), WINDOW_ERROR, w);
        }
    }

    private void drawWindowsField(DrawContext context, int x, int y, int w, int h, boolean focused) {
        roundedFill(context, x, y, w, h, 0xFFB4BDC7);
        roundedFill(context, x + 1, y + 1, w - 2, h - 2, 0xFFFFFFFF);
        if (promptError != null || focused) {
            context.fill(x + 3, y + h - 2, x + w - 3, y + h, promptError == null ? WINDOW_BLUE : WINDOW_ERROR);
        }
    }

    private void drawPinPrompt(DrawContext context, PinSettingsLayout panel, int mouseX, int mouseY) {
        boolean unlocking = prompt == Action.UNLOCK;
        boolean clearing = prompt == Action.CLEAR_PIN;
        int formX = panel.window().formX(), fieldY = panel.fieldY(), fieldWidth = panel.fieldWidth();
        label(context, text(unlocking ? "sign_in_pin" : clearing ? "remove_pin" : "set_pin"), formX, fieldY - 13, WINDOW_TEXT, fieldWidth);
        drawWindowsField(context, formX, fieldY, fieldWidth, PinSettingsLayout.FIELD_HEIGHT, true);
        int textY = fieldY + (PinSettingsLayout.FIELD_HEIGHT - textRenderer.fontHeight + 1) / 2;
        if (pin.isEmpty()) {
            label(context, text(unlocking || clearing ? "current_pin" : "new_pin"), formX + 6, textY, WINDOW_MUTED, fieldWidth - 12);
        } else {
            for (int i = 0; i < pin.length() && 12 + i * 6 < fieldWidth; i++) {
                int dotX = formX + 7 + i * 6;
                context.fill(dotX + 1, textY + 2, dotX + 3, textY + 3, WINDOW_TEXT);
                context.fill(dotX, textY + 3, dotX + 4, textY + 5, WINDOW_TEXT);
                context.fill(dotX + 1, textY + 5, dotX + 3, textY + 6, WINDOW_TEXT);
            }
        }
        label(context, promptError == null ? text("pin_hint") : promptError, formX,
            fieldY + PinSettingsLayout.FIELD_HEIGHT + 5, promptError == null ? WINDOW_MUTED : WINDOW_ERROR, fieldWidth);
        for (int i = 0; i < 12; i++) {
            String key = i < 9 ? Integer.toString(i + 1) : i == 9 ? "⌫" : i == 10 ? "0" : "×";
            windowsButton(context, panel.keyX(i), panel.keyY(i), panel.keyWidth(), panel.keyHeight(),
                Text.literal(key), mouseX, mouseY, false);
        }
    }

    private void windowsButton(DrawContext context, int x, int y, int w, int h, Text text, int mouseX, int mouseY, boolean primary) {
        boolean hover = hit(mouseX, mouseY, x, y, w, h);
        roundedFill(context, x, y, w, h, primary ? 0xFF005AAB : 0xFFD1D6DE);
        roundedFill(context, x + 1, y + 1, w - 2, h - 2,
            primary ? (hover ? 0xFF1975C5 : 0xFF0067C0) : (hover ? 0xFFE5EDF7 : 0xFFFFFFFF));
        windowsLabel(context, text, x, y, w, h, primary ? 0xFFFFFFFF : 0xFF202B38);
    }

    private void windowsLabel(DrawContext context, Text text, int x, int y, int w, int h, int color) {
        String caption = textRenderer.trimToWidth(text.getString(), w - 6);
        context.drawText(textRenderer, caption, x + (w - textRenderer.getWidth(caption)) / 2,
            y + (h - textRenderer.fontHeight + 1) / 2, color, false);
    }

    private void showMenu(int x, int y, Entry target) {
        List<MenuItem> items = target == null ? MenuItem.DESKTOP : MenuItem.FILE;
        int menuWidth = 104;
        for (MenuItem item : items) menuWidth = Math.max(menuWidth, textRenderer.getWidth(text(item.key)) + 32);
        menuWidth = Math.min(menuWidth, width - 2 * MENU_SCREEN_INSET);
        int left = menuOrigin(x, menuWidth, windowLeft, windowRight(), width);
        int top = menuOrigin(y, MENU_HEIGHT, windowTop, windowBottom(), height);
        menu = new Menu(left, top, menuWidth, target);
    }

    private static int menuOrigin(int cursor, int size, int windowStart, int windowEnd, int screenSize) {
        int min = Math.max(MENU_SCREEN_INSET, windowStart + 2);
        int max = Math.min(screenSize - MENU_SCREEN_INSET, windowEnd - 2) - size;
        if (max < min) {
            min = MENU_SCREEN_INSET;
            max = Math.max(min, screenSize - MENU_SCREEN_INSET - size);
        }
        return Math.clamp(cursor <= max ? cursor : cursor - size, min, max);
    }

    private void drawMenu(DrawContext context, int mouseX, int mouseY) {
        int x = menu.x, y = menu.y, w = menu.width;
        roundedFill(context, x - 2, y + 1, w + 4, MENU_HEIGHT + 3, 0x280B1422);
        roundedFill(context, x, y + 2, w + 2, MENU_HEIGHT, 0x380B1422);
        roundedFill(context, x, y, w, MENU_HEIGHT, 0xFFD1D6DE);
        roundedFill(context, x + 1, y + 1, w - 2, MENU_HEIGHT - 2, 0xFFF8F9FB);
        int separatorY = menu.rowY(menu.groupSize()) - MENU_SEPARATOR / 2 - 1;
        context.fill(x + 7, separatorY, x + w - 7, separatorY + 1, 0xFFDFE3E8);
        int hovered = menu.rowAt(mouseX, mouseY);
        for (int i = 0; i < menu.items().size(); i++) {
            MenuItem item = menu.items().get(i);
            int rowY = menu.rowY(i);
            boolean active = !item.upload() || !importBusy();
            if (active && hovered == i) roundedFill(context, x + MENU_PADDING, rowY, w - 2 * MENU_PADDING, MENU_ROW_HEIGHT, 0xFFE5EDF7);
            drawMenuIcon(context, item, x + 10, rowY + 4, active ? 0xFF53647B : 0xFF9AA4B0);
            label(context, text(item.key), x + 27, rowY + (MENU_ROW_HEIGHT - textRenderer.fontHeight + 1) / 2,
                active ? 0xFF202B38 : 0xFF78838F, w - 32);
        }
    }

    private static void roundedFill(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x + 3, y, x + w - 3, y + 1, color);
        context.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        context.fill(x, y + 3, x + w, y + h - 3, color);
        context.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        context.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    private static void drawMenuIcon(DrawContext context, MenuItem item, int x, int y, int color) {
        switch (item) {
            case NEW_FOLDER, OPEN -> {
                context.fill(x, y + 1, x + 4, y + 3, color);
                context.drawBorder(x, y + 2, 10, 7, color);
            }
            case UPLOAD_IMAGE -> {
                context.drawBorder(x, y, 10, 9, color);
                context.fill(x + 6, y + 2, x + 7, y + 3, color);
                context.fill(x + 2, y + 6, x + 8, y + 7, color);
                context.fill(x + 3, y + 5, x + 5, y + 6, color);
            }
            case UPLOAD_VIDEO -> {
                context.drawBorder(x, y, 10, 9, color);
                for (int i = 0; i < 3; i++) context.fill(x + 4 + i, y + 2 + i, x + 5 + i, y + 7 - i, color);
            }
            case RENAME -> {
                context.fill(x, y + 2, x + 10, y + 3, color);
                context.fill(x + 4, y + 2, x + 6, y + 9, color);
            }
            case DELETE -> {
                context.fill(x + 3, y, x + 7, y + 1, color);
                context.fill(x, y + 1, x + 10, y + 2, color);
                context.drawBorder(x + 2, y + 3, 6, 6, color);
            }
        }
    }

    private void button(DrawContext context, int x, int y, int w, int h, Text text, int mouseX, int mouseY) {
        button(context, x, y, w, h, text, mouseX, mouseY, true);
    }

    private void button(DrawContext context, int x, int y, int w, int h, Text text, int mouseX, int mouseY, boolean active) {
        boolean hovered = hit(mouseX, mouseY, x, y, w, h);
        DetectiveTheme.buttonFace(context, x, y, w, h, active, hovered);
        DetectiveTheme.label(context, textRenderer, text, x, y, w, h, active, hovered);
    }

    private void centered(DrawContext context, Text text, int x, int y, int color) {
        context.drawCenteredTextWithShadow(textRenderer, text, x, y, color);
    }

    private void label(DrawContext context, Text text, int x, int y, int color, int maxWidth) {
        if (maxWidth > 0) context.drawText(textRenderer, textRenderer.trimToWidth(text.getString(), maxWidth), x, y, color, false);
    }

    private void drawWrapped(DrawContext context, Text text, int x, int y, int w, int color) {
        if (w < 12) return;
        for (var line : textRenderer.wrapLines(text, w)) {
            context.drawText(textRenderer, line, x, y, color, false);
            y += 11;
        }
    }

    private static void drawIcon(DrawContext context, Kind kind, int x, int y) {
        context.fill(x + 1, y + 3, x + 19, y + 17, 0x7607101F);
        switch (kind) {
            case FOLDER -> {
                context.fill(x, y + 1, x + 8, y + 5, 0xFFFFD982);
                context.fill(x, y + 4, x + 18, y + 16, 0xFFE79C3D);
                context.fill(x + 1, y + 5, x + 17, y + 15, 0xFFFFC765);
                context.fill(x + 1, y + 5, x + 17, y + 6, 0xFFFFE5A1);
            }
            case IMAGE -> {
                context.fill(x, y + 1, x + 18, y + 16, 0xFFE8F4FF);
                context.fill(x + 2, y + 3, x + 16, y + 14, 0xFF437AB9);
                context.fill(x + 11, y + 5, x + 14, y + 8, 0xFFFFD894);
                context.fill(x + 3, y + 11, x + 15, y + 14, 0xFF76D0BA);
                context.fill(x + 5, y + 8, x + 9, y + 13, 0xFF76D0BA);
            }
            case VIDEO -> {
                context.fill(x, y + 1, x + 18, y + 16, 0xFFDDD9FF);
                context.fill(x + 3, y + 3, x + 15, y + 14, 0xFF524894);
                context.fill(x + 7, y + 5, x + 9, y + 12, 0xFFFFFFFF);
                context.fill(x + 9, y + 6, x + 11, y + 11, 0xFFFFFFFF);
                context.fill(x + 11, y + 7, x + 13, y + 10, 0xFFFFFFFF);
            }
        }
    }

    private static boolean hit(double x, double y, int left, int top, int w, int h) {
        return x >= left && y >= top && x < left + w && y < top + h;
    }

    private Entry fileAt(double x, double y) {
        int left = gridLeft(), top = gridTop(), cell = cellWidth();
        if (!hit(x, y, left, top, gridColumns() * cell, gridRows() * ICON_ROW) || y >= workBottom()) return null;
        int px = (int) x - left, py = (int) y - top;
        if (px % cell >= cell - 2 || py % ICON_ROW >= ICON_ROW - 2) return null;
        int index = (scroll + px / cell) * gridRows() + py / ICON_ROW;
        return index < files.size() ? files.get(index) : null;
    }

    private boolean inViewer(double x, double y) {
        return hit(x, y, viewerLeft(), viewerTop(), viewerRight() - viewerLeft(), viewerBottom() - viewerTop());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (prompt != null) return promptClick(x, y, button);
        if (desktop.locked()) return true;
        if (menu != null) {
            Menu openMenu = menu;
            menu = null;
            if (button == 0) {
                int row = openMenu.rowAt(x, y);
                if (row >= 0) {
                    Entry target = openMenu.target;
                    switch (openMenu.items().get(row)) {
                        case NEW_FOLDER -> newFolder();
                        case UPLOAD_IMAGE -> browse(Kind.IMAGE);
                        case UPLOAD_VIDEO -> browse(Kind.VIDEO);
                        case OPEN -> open(target);
                        case RENAME -> rename(target);
                        case DELETE -> confirmDelete(target);
                    }
                }
                return true;
            }
        }
        if (!hit(x, y, windowLeft, windowTop, windowWidth, windowHeight)) return true;
        int split = viewerLeft();
        Entry target = fileAt(x, y);
        if (button == 1) {
            selected = target == null ? null : target.id();
            lastClick = 0;
            showMenu((int) x, (int) y, target);
            return true;
        }
        if (button != 0) return true;
        if (target == null && hit(x, y, gridLeft(), gridTop(), gridRight() - gridLeft(), workBottom() - gridTop())) {
            selected = null;
            lastClick = 0;
        }
        if (hit(x, y, gridLeft(), chromeY(), 19, 17)) up();
        else if (opened != null && hit(x, y, viewerRight() - 19, chromeY(), 19, 17)) closeMedia(true);
        else if (openedBytes != null && hit(x, y, saveLeft(), chromeY(), SAVE_WIDTH, 17)) saveMedia();
        else if (target != null) {
            long now = Util.getMeasuringTimeMs();
            if (target.id().equals(selected) && now - lastClick < 350) open(target);
            else selected = target.id();
            lastClick = now;
        } else if (media != null && media.video()) {
            if (hit(x, y, split + 29, viewerBottom() + 4, viewerRight() - split - 29, 17)) {
                seeking = true;
                seek(x);
            } else if (hit(x, y, split, viewerBottom() + 6, 24, 18) || inViewer(x, y)) media.toggle();
        } else if (media != null && media.width() > 0 && inViewer(x, y)) {
            panning = true;
        }
        return true;
    }

    private boolean promptClick(double x, double y, int button) {
        if (button != 0) return true;
        PromptWindow panel = promptWindow();
        if (panel.overClose(x, y) || hit(x, y, panel.cancelX(), panel.buttonY(), panel.buttonWidth(), WINDOW_BUTTON)) {
            cancelPrompt();
        } else if (hit(x, y, panel.confirmX(), panel.buttonY(), panel.buttonWidth(), WINDOW_BUTTON)) {
            submit();
        } else if (hit(x, y, panel.x(), panel.y(), panel.width(), WINDOW_BAR)) {
            grabX = (int) x - panel.x();
            grabY = (int) y - panel.y();
            draggingPrompt = true;
        } else if (name != null) {
            FileDialog file = new FileDialog(panel);
            if (hit(x, y, file.formX(), file.fieldY(), file.formWidth(), FileDialog.FIELD_HEIGHT)) {
                focusDialog(DialogFocus.FIELD);
                name.onClick(x, y);
                nameDragAnchor = name.getCursor();
            }
        } else if (!filePrompt()) {
            PinSettingsLayout keys = new PinSettingsLayout(panel);
            for (int i = 0; i < 12; i++) {
                if (hit(x, y, keys.keyX(i), keys.keyY(i), keys.keyWidth(), keys.keyHeight())) {
                    pressPinKey(i);
                    break;
                }
            }
        }
        return true;
    }

    private void pressPinKey(int key) {
        if (key == 9) backspace();
        else if (key == 11) {
            pin.setLength(0);
            promptError = null;
        } else digit(key == 10 ? '0' : (char) ('1' + key));
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (prompt != null) {
            if (button == 0 && draggingPrompt) {
                PromptWindow panel = promptWindow();
                promptOffsetX = Math.clamp((int) x - grabX, windowLeft + 4, windowRight() - panel.width() - 4)
                    - (windowLeft + (windowWidth - panel.width()) / 2);
                promptOffsetY = Math.clamp((int) y - grabY, windowTop + 4, windowBottom() - panel.height() - 4)
                    - (windowTop + (windowHeight - panel.height()) / 2);
                if (name != null) {
                    FileDialog file = new FileDialog(promptWindow());
                    name.setX(file.formX() + 6);
                    name.setY(file.fieldY() + 6);
                }
            } else if (button == 0 && name != null && nameDragAnchor >= 0) {
                name.onClick(x, y);
                name.setSelectionEnd(nameDragAnchor);
            }
            return true;
        }
        if (button == 0 && menu == null && media != null) {
            if (seeking) { seek(x); return true; }
            if (panning) {
                panX += dx;
                panY += dy;
                clampPan();
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) {
            draggingPrompt = false;
            nameDragAnchor = -1;
            panning = false;
            if (seeking && media != null) {
                seek(x);
                media.seek(seekFraction);
                seeking = false;
            }
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (prompt != null || menu != null) return true;
        if (hit(x, y, gridLeft(), gridTop(), gridRight() - gridLeft(), workBottom() - gridTop())) {
            scroll -= (int) Math.signum(vertical != 0 ? vertical : horizontal);
            clampScroll();
        } else if (inViewer(x, y) && media != null && !media.video() && media.width() > 0) {
            if (hasControlDown()) {
                zoom = (float) Math.clamp(zoom * Math.pow(1.18, vertical), 0.1, 64);
            } else {
                double h = media.height() * fit(false) * zoom;
                if (h > viewerBottom() - viewerTop() - 4) panY += 28 * vertical;
                else zoom = (float) Math.clamp(zoom * Math.pow(1.18, vertical), 0.1, 64);
            }
            clampPan();
        }
        return true;
    }

    private double fit(boolean contain) {
        double horizontal = Math.max(1, viewerRight() - viewerLeft() - 4) / (double) media.width();
        double vertical = Math.max(1, viewerBottom() - viewerTop() - 4) / (double) media.height();
        if (contain || media.height() <= media.width() * 1.4) return Math.min(horizontal, vertical);
        return horizontal;
    }

    private void clampPan() {
        double scale = fit(false) * zoom;
        double extraX = Math.max(0, scale * media.width() - (viewerRight() - viewerLeft() - 4)) / 2;
        double extraY = Math.max(0, scale * media.height() - (viewerBottom() - viewerTop() - 4));
        panX = Math.clamp(panX, -extraX, extraX);
        panY = Math.clamp(panY, -extraY, 0);
    }

    private void seek(double x) {
        int left = viewerLeft() + 29;
        seekFraction = Math.clamp((x - left) / Math.max(1, viewerRight() - left), 0, 1);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (prompt != null) cancelPrompt();
            else if (menu != null) menu = null;
            else if (opened != null) closeMedia(true);
            else close();
            return true;
        }
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (prompt != null) {
            if (filePrompt()) {
                if (key == GLFW.GLFW_KEY_TAB) cycleDialogFocus(hasShiftDown());
                else if (enter || (key == GLFW.GLFW_KEY_SPACE && dialogFocus != DialogFocus.FIELD)) {
                    if (dialogFocus == DialogFocus.CANCEL) cancelPrompt();
                    else submit();
                } else if (name != null && dialogFocus == DialogFocus.FIELD) name.keyPressed(key, scan, mods);
            } else if (enter) submit();
            else if (key == GLFW.GLFW_KEY_BACKSPACE) backspace();
            return true;
        }
        if (menu != null || desktop.locked()) return true;
        Entry target = find(selected);
        if (key == GLFW.GLFW_KEY_N && hasControlDown() && hasShiftDown()) newFolder();
        else if (key == GLFW.GLFW_KEY_DELETE && target != null) confirmDelete(target);
        else if (key == GLFW.GLFW_KEY_P) password();
        else if (key == GLFW.GLFW_KEY_BACKSPACE) up();
        else if (enter && target != null) open(target);
        else if (key == GLFW.GLFW_KEY_SPACE && media != null && media.video()) media.toggle();
        return true;
    }

    private void cycleDialogFocus(boolean backwards) {
        if (name == null) focusDialog(dialogFocus == DialogFocus.CONFIRM ? DialogFocus.CANCEL : DialogFocus.CONFIRM);
        else focusDialog(switch (dialogFocus) {
            case FIELD -> backwards ? DialogFocus.CANCEL : DialogFocus.CONFIRM;
            case CONFIRM -> backwards ? DialogFocus.FIELD : DialogFocus.CANCEL;
            case CANCEL -> backwards ? DialogFocus.CONFIRM : DialogFocus.FIELD;
        });
    }

    @Override public boolean charTyped(char chr, int modifiers) {
        if (name != null && dialogFocus == DialogFocus.FIELD) name.charTyped(chr, modifiers);
        else if (prompt != null && !filePrompt()) digit(chr);
        return true;
    }

    private void digit(char chr) {
        if (chr >= '0' && chr <= '9' && pin.length() < 8) {
            pin.append(chr);
            promptError = null;
        }
    }
    private void backspace() {
        if (!pin.isEmpty()) pin.deleteCharAt(pin.length() - 1);
        promptError = null;
    }
    private boolean duplicateName(UUID parent, String value, UUID except) {
        return desktop.entries().stream().anyMatch(entry -> entry.parent().equals(parent)
            && !entry.id().equals(except) && entry.name().equalsIgnoreCase(value));
    }
    private void newFolder() {
        String base = text("new_folder").getString(), suggestion = base;
        for (int suffix = 2; duplicateName(folder, suggestion, null); suffix++) suggestion = base + " (" + suffix + ")";
        prompt(Action.FOLDER, folder, suggestion);
        name.setCursorToEnd(false);
        name.setSelectionEnd(0);
    }
    public boolean renameSelection() {
        if (prompt != null || menu != null || desktop.locked()) return false;
        Entry target = find(selected);
        if (target == null) return false;
        rename(target);
        return true;
    }
    private void rename(Entry target) {
        prompt(Action.RENAME, target.id(), target.name());
        int extension = target.kind() == Kind.FOLDER ? -1 : target.name().lastIndexOf('.');
        name.setCursor(extension > 0 && extension < target.name().length() - 1 ? extension : name.getText().length(), false);
        name.setSelectionEnd(0);
    }
    private void confirmDelete(Entry target) { prompt(Action.DELETE, target.id(), ""); }
    private void password() { prompt(desktop.hasPin() ? Action.CLEAR_PIN : Action.SET_PIN, ComputerFiles.ROOT, ""); }
    private void prompt(Action action, UUID target, String initial) {
        menu = null;
        prompt = action;
        promptTarget = target;
        promptOffsetX = promptOffsetY = 0;
        draggingPrompt = false;
        nameDragAnchor = -1;
        seeking = panning = false;
        dialogFocus = action == Action.DELETE ? DialogFocus.CANCEL : DialogFocus.FIELD;
        pin.setLength(0);
        promptError = null;
        setupName(initial);
    }
    private void cancelPrompt() {
        if (prompt == Action.UNLOCK) close();
        else closePrompt();
    }
    private void closePrompt() {
        prompt = null;
        promptTarget = null;
        draggingPrompt = false;
        nameDragAnchor = -1;
        pin.setLength(0);
        promptError = null;
        setupName("");
    }
    private void submit() {
        UUID target = promptTarget == null ? ComputerFiles.ROOT : promptTarget;
        if (filePrompt()) {
            Entry entry = find(target);
            if ((prompt != Action.FOLDER || !target.equals(ComputerFiles.ROOT)) && entry == null) {
                promptError = text("item_missing");
                return;
            }
            if (prompt == Action.DELETE) {
                if (desktop.entries().stream().anyMatch(child -> child.parent().equals(target))) {
                    promptError = text("folder_not_empty");
                    return;
                }
                send(Action.DELETE, target, "", 0);
            } else {
                String value = ComputerFiles.cleanName(name.getText());
                if (value == null || duplicateName(prompt == Action.FOLDER ? target : entry.parent(), value,
                    prompt == Action.RENAME ? target : null)) {
                    promptError = text(value == null ? "invalid_name" : "duplicate_name");
                    focusDialog(DialogFocus.FIELD);
                    return;
                }
                send(prompt, target, value, 0);
            }
            closePrompt();
            return;
        }
        if (!ComputerFiles.validPin(pin.toString())) {
            promptError = text("pin_hint");
            return;
        }
        send(prompt, target, pin.toString(), 0);
        pin.setLength(0);
        if (prompt != Action.UNLOCK && prompt != Action.CLEAR_PIN) closePrompt();
    }

    private Entry find(UUID id) {
        if (id == null) return null;
        for (Entry entry : desktop.entries()) if (entry.id().equals(id)) return entry;
        return null;
    }
    private void refreshFiles() {
        if (!folder.equals(ComputerFiles.ROOT) && find(folder) == null) folder = ComputerFiles.ROOT;
        files = desktop.entries().stream().filter(entry -> entry.parent().equals(folder))
            .sorted(Comparator.comparing((Entry entry) -> entry.kind() != Kind.FOLDER)
                .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)).toList();
        clampScroll();
    }
    private void up() {
        Entry current = find(folder);
        if (current == null) return;
        navigate(current.parent());
    }
    private void navigate(UUID id) {
        closeMedia(true);
        folder = id;
        scroll = 0;
        selected = null;
        refreshFiles();
    }
    private void open(Entry entry) {
        if (entry.kind() == Kind.FOLDER) { navigate(entry.id()); return; }
        if (upload != null || reading) { show(text("busy")); return; }
        closeMedia(true);
        opened = entry;
        clampScroll();
        incoming = new ByteArrayOutputStream(Math.min(entry.size(), 256 * 1024));
        transferAt = Util.getMeasuringTimeMs();
        send(Action.OPEN, entry.id(), "", ++downloadRequest);
    }
    private void saveMedia() {
        if (saving || desktop.locked() || opened == null || openedBytes == null) return;
        Entry file = opened;
        byte[] data = openedBytes;
        var main = client;
        Path gameDirectory = main.runDirectory.toPath();
        String version = main.getGameVersion();
        saving = true;
        Thread.ofVirtual().name("detect-media-save").start(() -> {
            Text result;
            try {
                Path saved = ComputerExports.save(gameDirectory, version, file, data);
                result = text("saved", saved.toString());
            } catch (IOException | SecurityException e) {
                DimdMod.LOGGER.warn("Computer media export failed", e);
                result = text("save_error");
            }
            Text message = result;
            main.execute(() -> {
                saving = false;
                if (main.currentScreen == this) show(message);
            });
        });
    }

    private void closeMedia(boolean tellServer) {
        if (tellServer && incoming != null) send(Action.CANCEL, ComputerFiles.ROOT, "", 0);
        if (media != null) media.close();
        media = null;
        incoming = null;
        openedBytes = null;
        opened = null;
        zoom = 1;
        panX = 0;
        panY = 0;
        panning = false;
        seeking = false;
        clampScroll();
    }

    private boolean importBusy() {
        return incoming != null || reading || upload != null || !queued.isEmpty();
    }

    private void browse(Kind kind) {
        if (desktop.locked() || prompt != null) return;
        if (importBusy()) { show(text("busy")); return; }
        List<Path> paths;
        try {
            paths = kind == Kind.IMAGE
                ? LocalFileDialog.open(text("import_image"), "PNG / JPG / BMP", true, "*.png", "*.jpg", "*.jpeg", "*.bmp")
                : LocalFileDialog.open(text("import_video"), "H.264 MP4 / MOV", true, "*.mp4", "*.mov");
        } catch (RuntimeException | LinkageError ex) {
            show(Text.translatable("gui.pocket_inspect.file_picker_error"));
            return;
        }
        if (paths.isEmpty()) return;
        if (paths.size() > IMPORT_LIMIT) { show(text("import_limit", IMPORT_LIMIT)); return; }
        for (Path path : paths) {
            String fileName = path.getFileName() == null ? null : ComputerFiles.cleanName(path.getFileName().toString());
            if (fileName == null || Kind.fromName(fileName) != kind) {
                queued.clear();
                show(text("format"));
                return;
            }
            queued.add(new LocalFile(path, folder, fileName));
        }
        nextUpload();
    }

    private void nextUpload() {
        LocalFile source = queued.poll();
        if (source == null) return;
        reading = true;
        var main = client;
        Thread.ofVirtual().name("detect-import").start(() -> {
            byte[] bytes = null;
            try {
                if (!Files.isRegularFile(source.path) || Files.size(source.path) > ComputerFiles.MAX_MEDIA) throw new IOException();
                try (var stream = Files.newInputStream(source.path)) { bytes = stream.readNBytes(ComputerFiles.MAX_MEDIA + 1); }
            } catch (IOException | SecurityException ignored) { }
            byte[] result = bytes;
            main.execute(() -> {
                if (main.currentScreen != this) return;
                reading = false;
                if (desktop.locked()) { queued.clear(); return; }
                if (result == null || result.length == 0 || result.length > ComputerFiles.MAX_MEDIA) {
                    show(text("size"));
                    nextUpload();
                    return;
                }
                upload = result;
                sent = 0;
                ready = false;
                transferAt = Util.getMeasuringTimeMs();
                send(Action.BEGIN_UPLOAD, source.folder, source.name, result.length);
            });
        });
    }

    private void send(Action action, UUID target, String value, int size) {
        ClientPlayNetworking.send(new Command(handler.syncId, action, target, value, size));
    }

    @Override protected void handledScreenTick() {
        super.handledScreenTick();
        if (upload != null && ready) {
            int count = 0;
            while (sent < upload.length && count++ < ComputerFiles.CHUNKS_PER_TICK) {
                int end = Math.min(sent + ComputerFiles.CHUNK, upload.length);
                boolean batchEnd = end == upload.length || count == ComputerFiles.CHUNKS_PER_TICK;
                ClientPlayNetworking.send(new Upload(handler.syncId, batchEnd, Arrays.copyOfRange(upload, sent, end)));
                sent = end;
            }
            ready = false;
        }
        if ((upload != null || incoming != null) && Util.getMeasuringTimeMs() - transferAt > 30_000) {
            send(Action.CANCEL, ComputerFiles.ROOT, "", 0);
            upload = null;
            closeMedia(false);
            queued.clear();
            show(text("notice_io"));
        }
    }

    void receive(Download packet) {
        if (packet.sync() != handler.syncId || packet.request() != downloadRequest || opened == null
            || incoming == null || !opened.id().equals(packet.file())) return;
        transferAt = Util.getMeasuringTimeMs();
        if (incoming.size() + packet.chunk().length > opened.size()) { closeMedia(false); show(text("notice_io")); return; }
        incoming.writeBytes(packet.chunk());
        if (!packet.done()) return;
        if (incoming.size() == opened.size() && incoming.size() > 0) {
            openedBytes = incoming.toByteArray();
            media = new ComputerMedia(client, opened.kind(), openedBytes);
        } else {
            closeMedia(false);
            show(text("notice_io"));
        }
        incoming = null;
    }

    void receive(State packet) {
        if (packet.sync() != handler.syncId) return;
        Desktop previous = desktop;
        desktop = packet.desktop();
        if (desktop.locked() && !previous.locked()) {
            closeMedia(false);
            upload = null;
            queued.clear();
            prompt(Action.UNLOCK, ComputerFiles.ROOT, "");
        } else if ((!desktop.locked() && prompt == Action.UNLOCK) || (!desktop.hasPin() && prompt == Action.CLEAR_PIN)) closePrompt();
        refreshFiles();
        if (opened != null && find(opened.id()) == null) closeMedia(true);
        Notice status = packet.notice();
        if (status == Notice.READY) {
            ready = true;
            transferAt = Util.getMeasuringTimeMs();
            return;
        }
        if (status == Notice.NONE) return;
        Text message = text("notice_" + status.name().toLowerCase(Locale.ROOT));
        if (status == Notice.WRONG_PIN || status == Notice.WAIT) {
            pin.setLength(0);
            if (prompt == Action.UNLOCK || prompt == Action.CLEAR_PIN) {
                promptError = message;
                return;
            }
        }
        if (status == Notice.IO && incoming != null) closeMedia(false);
        show(message);
        if (upload != null && (status == Notice.UPLOADED || status == Notice.INVALID || status == Notice.IO || status == Notice.EXISTS_OR_FULL)) {
            upload = null;
            nextUpload();
        }
    }

    private void show(Text value) {
        notice = value;
        noticeUntil = Util.getMeasuringTimeMs() + 5000;
    }

    @Override public void removed() {
        closeMedia(false);
        upload = null;
        queued.clear();
        super.removed();
    }

    private enum MenuItem {
        NEW_FOLDER("new_folder"), UPLOAD_IMAGE("import_image"), UPLOAD_VIDEO("import_video"),
        OPEN("open"), RENAME("rename"), DELETE("delete");

        private static final List<MenuItem> DESKTOP = List.of(NEW_FOLDER, UPLOAD_IMAGE, UPLOAD_VIDEO);
        private static final List<MenuItem> FILE = List.of(OPEN, RENAME, DELETE);
        private final String key;
        MenuItem(String key) { this.key = key; }
        boolean upload() { return this == UPLOAD_IMAGE || this == UPLOAD_VIDEO; }
    }

    private record Menu(int x, int y, int width, Entry target) {
        List<MenuItem> items() { return target == null ? MenuItem.DESKTOP : MenuItem.FILE; }
        int groupSize() { return target == null ? 1 : 2; }
        int rowY(int row) {
            return y + MENU_PADDING + row * MENU_ROW_HEIGHT + (row < groupSize() ? 0 : MENU_SEPARATOR);
        }
        int rowAt(double mouseX, double mouseY) {
            for (int row = 0; row < items().size(); row++) {
                if (hit(mouseX, mouseY, x + MENU_PADDING, rowY(row), width - 2 * MENU_PADDING, MENU_ROW_HEIGHT)) return row;
            }
            return -1;
        }
    }
    private enum DialogFocus { FIELD, CONFIRM, CANCEL }

    private record PromptWindow(int x, int y, int width, int height) {
        int formX() { return x + 12; }
        int formWidth() { return width - 24; }
        int closeX() { return x + width - 27; }
        boolean overClose(double mx, double my) { return hit(mx, my, closeX(), y + 2, 24, WINDOW_BUTTON); }
        int footerY() { return y + height - 29; }
        int buttonY() { return footerY() + 5; }
        int buttonWidth() { return Math.min(66, (formWidth() - 6) / 2); }
        int confirmX() { return x + width - 12 - buttonWidth(); }
        int cancelX() { return confirmX() - 6 - buttonWidth(); }
    }

    private record FileDialog(PromptWindow window) {
        static final int FIELD_HEIGHT = 22;
        int formX() { return window.formX(); }
        int formWidth() { return window.formWidth(); }
        int fieldY() { return window.y() + 43; }
        int statusY() { return fieldY() + FIELD_HEIGHT + 5; }
    }

    private record PinSettingsLayout(PromptWindow window) {
        static final int FIELD_HEIGHT = 19;
        int fieldY() { return window.y() + Math.max(39, window.height() / 2 - 13); }
        int fieldWidth() { return keyX(0) - window.formX() - 10; }
        int keyWidth() { return Math.min(26, (window.width() - 24) / 9); }
        int keyHeight() { return Math.min(19, (window.height() - 63) / 4); }
        int keyX(int index) { return window.x() + window.width() - 12 - (3 - index % 3) * (keyWidth() + 3) + 3; }
        int keyY(int index) {
            int center = (window.y() + WINDOW_BAR + window.footerY()) / 2;
            return center - (4 * keyHeight() + 6) / 2 + index / 3 * (keyHeight() + 2);
        }
    }

    private record LocalFile(Path path, UUID folder, String name) {}
}
