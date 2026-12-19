package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets.*;

import java.nio.file.Path;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

final class MannequinScreen extends Screen {
    private static final String KEY = "gui.pocket_inspect.mannequin.";
    private static final byte[] NO_PIXELS = new byte[0];
    private final Open session;
    private int source = KEEP;
    private int arms;
    private String account;
    private byte[] pixels = NO_PIXELS;
    private String filename = "";
    private Text status;
    private String bindingLabel;
    private boolean importing;
    private boolean waiting;
    private boolean expired;
    private int waitTicks;
    private TextFieldWidget accountField;
    private ButtonWidget importButton;
    private ButtonWidget bindButton;
    private ButtonWidget saveButton;
    private ButtonWidget armButton;

    MannequinScreen(Open session) {
        super(text("title"));
        this.session = session;
        arms = session.arms() == WIDE || session.arms() == SLIM ? session.arms() : AUTO;
        account = session.account();
        bindingLabel = session.role();
        status = switch (session.source()) {
            case ACCOUNT -> text("current_account", account);
            case LOCAL -> text("current_local");
            default -> text("current_steve");
        };
    }

    @Override protected void init() {
        int left = left();
        int top = top();
        int innerWidth = panelWidth() - 24;
        int buttonWidth = (innerWidth - 6) / 2;
        accountField = new TextFieldWidget(textRenderer, left + 12, top + 45, innerWidth, 20, text("account"));
        accountField.setMaxLength(36);
        accountField.setPlaceholder(text("account_placeholder"));
        accountField.setText(account);
        accountField.setChangedListener(value -> {
            account = value;
            source = ACCOUNT;
            status = text("pending_account");
            refresh();
        });
        addDrawableChild(accountField);
        importButton = addDrawableChild(new DetectiveButton(left + 12, top + 72, buttonWidth, 20,
            text("browse"), button -> browse()));
        bindButton = addDrawableChild(new DetectiveButton(left + 18 + buttonWidth, top + 72, innerWidth - buttonWidth - 6, 20,
            text("bind_identity"), button -> client.setScreen(IdentityScreen.binding(this, session.token()))));
        armButton = addDrawableChild(new DetectiveButton.Cycle(left + 12, top + 112, innerWidth, 20, 3, arms,
            value -> Text.translatable("options.generic_value", text("arms"), text(switch (value) {
                case WIDE -> "wide";
                case SLIM -> "slim";
                default -> "auto";
            })), value -> arms = value));
        saveButton = addDrawableChild(new DetectiveButton(left + 12, top + 145, innerWidth, 20,
            text("save"), button -> save()));
        refresh();
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        int left = left();
        int top = top();
        int right = left + panelWidth();
        DetectiveTheme.panel(context, left, top, panelWidth(), 176);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, DetectiveTheme.INK);
        context.drawTextWithShadow(textRenderer, text("account"), left + 12, top + 33, DetectiveTheme.INK);
        context.enableScissor(left + 12, top + 96, right - 12, top + 109);
        context.drawTextWithShadow(textRenderer, status, left + 12, top + 98, DetectiveTheme.MUTED);
        context.disableScissor();
    }

    private void browse() {
        if (importing || waiting || expired) return;
        try {
            var paths = LocalFileDialog.open(text("browse"), "PNG", false, "*.png");
            if (!paths.isEmpty()) importSkin(paths.getFirst());
        } catch (RuntimeException | LinkageError ex) {
            status = Text.translatable("gui.pocket_inspect.file_picker_error");
        }
    }

    private void importSkin(Path path) {
        importing = true;
        status = text("importing");
        refresh();
        var game = client;
        Thread.ofVirtual().name("detect-mannequin-import").start(() -> {
            byte[] received;
            try {
                received = MannequinSkinImport.read(path);
            } catch (Exception ex) {
                received = null;
            }
            byte[] imported = received;
            game.execute(() -> {
                if (game.currentScreen != this) return;
                importing = false;
                if (imported == null) {
                    status = text("invalid_png");
                } else {
                    source = LOCAL;
                    pixels = imported;
                    filename = path.getFileName().toString();
                    status = text("imported", filename);
                }
                refresh();
            });
        });
    }

    private void save() {
        if (waiting || expired || importing || (source == ACCOUNT && account.isBlank())) return;
        waiting = true;
        waitTicks = 0;
        status = text(source == ACCOUNT ? "looking_up" : "saving");
        refresh();
        ClientPlayNetworking.send(new Save(session.token(), source, source == ACCOUNT ? account.strip() : "", arms,
            source == LOCAL ? pixels : NO_PIXELS));
    }

    void setBindingLabel(String role) {
        bindingLabel = role;
        status = text("bound", role);
    }

    void clearBindingLabel() {
        if (status.equals(text("bound", bindingLabel))) status = Text.empty();
        bindingLabel = "";
        if (bindButton != null) bindButton.setTooltip(null);
    }

    void receive(Result result) {
        if (!session.token().equals(result.token())) return;
        waiting = false;
        switch (result.status()) {
            case SAVED -> {
                if (client.player != null) client.player.sendMessage(text("saved"), true);
                close();
                return;
            }
            case NOT_FOUND -> status = text("not_found");
            case INVALID -> status = text("invalid_id");
            default -> {
                expired = true;
                status = text("unavailable");
            }
        }
        refresh();
    }

    @Override public void tick() {
        if (waiting && ++waitTicks > 20 * 20) receive(new Result(session.token(), UNAVAILABLE));
    }

    @Override public boolean shouldPause() { return false; }

    @Override public boolean shouldCloseOnEsc() { return !waiting; }

    private void refresh() {
        boolean editable = !importing && !waiting && !expired;
        accountField.setEditable(editable);
        importButton.active = editable;
        bindButton.active = editable;
        bindButton.setTooltip(bindingLabel.isEmpty() ? null : Tooltip.of(text("bound", bindingLabel)));
        armButton.active = editable;
        saveButton.active = editable && (source != ACCOUNT || !account.isBlank());
    }

    private int panelWidth() { return Math.min(290, width - 12); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return Math.max(2, (height - 176) / 2); }
    private static Text text(String key, Object... args) { return Text.translatable(KEY + key, args); }
}
