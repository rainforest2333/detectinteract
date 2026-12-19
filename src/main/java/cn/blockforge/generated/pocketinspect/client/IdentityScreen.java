package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.identity.IdentityPackets.*;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

abstract class IdentityScreen extends Screen {
    private final Screen parent;
    private final int panelHeight;

    private IdentityScreen(Screen parent, Text title, int panelHeight) {
        super(title);
        this.parent = parent;
        this.panelHeight = panelHeight;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(OpenAdmin.ID, (payload, context) ->
            context.client().setScreen(new Menu()));
        ClientPlayNetworking.registerGlobalReceiver(Page.ID, (payload, context) -> {
            if (context.client().currentScreen instanceof ListPage screen) screen.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(Notice.ID, (payload, context) -> {
            if (context.client().currentScreen instanceof RegisterForm screen && payload.kind() == ADMIN) {
                screen.receive(payload.status());
            } else if (context.client().currentScreen instanceof ListPage screen && payload.kind() == BIND) {
                screen.receive(payload);
            } else if (payload.kind() == RESET_IDENTITIES || payload.kind() == RESET_VOTES) {
                var screen = context.client().currentScreen;
                if (NONE.equals(payload.token()) && payload.status() == OK) {
                    if (payload.kind() == RESET_IDENTITIES) IdentityLabels.clear();
                    if (screen instanceof ListPage list) list.onReset(payload.kind());
                    if (payload.kind() == RESET_IDENTITIES && screen instanceof MannequinScreen mannequin) {
                        mannequin.clearBindingLabel();
                    }
                } else if (screen instanceof Menu menu) {
                    menu.receive(payload);
                }
            }
        });
    }

    static Screen binding(MannequinScreen parent, UUID token) {
        return new ListPage(parent, BIND, token, text("bind"));
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() { return false; }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        int left = left();
        int right = left + panelWidth();
        int top = top();
        DetectiveTheme.panel(context, left, top, panelWidth(), panelHeight);
        context.enableScissor(left + 10, top + 6, right - 10, top + 22);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 10, DetectiveTheme.INK);
        context.disableScissor();
    }

    final int panelWidth() { return Math.min(330, width - 12); }
    final int left() { return (width - panelWidth()) / 2; }
    final int top() { return Math.max(2, (height - panelHeight) / 2); }

    final ButtonWidget button(Text label, int x, int y, int width, ButtonWidget.PressAction onPress) {
        return addDrawableChild(new DetectiveButton(left() + x, top() + y, width, 20, label, onPress));
    }

    static Text text(String key, Object... args) {
        return Text.translatable("gui.pocket_inspect.identity." + key, args);
    }

    private static final class Menu extends IdentityScreen {
        private Text status = Text.empty();
        private ButtonWidget resetIdentities;
        private ButtonWidget resetVotes;
        private UUID resetRequest;
        private int waitTicks;

        private Menu() {
            super(null, text("title"), 162);
        }

        @Override protected void init() {
            int innerWidth = panelWidth() - 24;
            button(text("set"), 12, 25, innerWidth, button -> client.setScreen(new RegisterForm(this)));
            button(text("votes"), 12, 49, innerWidth, button -> client.setScreen(new ListPage(this, TOTALS, NONE, text("votes"))));
            resetIdentities = button(text("reset_identities"), 12, 73, innerWidth, button -> reset(RESET_IDENTITIES));
            resetVotes = button(text("reset_votes"), 12, 97, innerWidth, button -> reset(RESET_VOTES));
            button(Text.translatable("gui.done"), 12, 121, innerWidth, button -> close());
            refresh();
        }

        private void reset(int kind) {
            if (!ClientPlayNetworking.canSend(Reset.ID)) {
                status = text("unavailable");
                return;
            }
            resetRequest = UUID.randomUUID();
            waitTicks = 0;
            status = text("loading");
            refresh();
            ClientPlayNetworking.send(new Reset(kind, resetRequest));
        }

        private void receive(Notice notice) {
            if (!notice.token().equals(resetRequest)) return;
            resetRequest = null;
            status = notice.status() != OK ? text("unavailable") :
                text(notice.kind() == RESET_IDENTITIES ? "identities_reset" : "votes_reset");
            refresh();
        }

        private void refresh() {
            resetIdentities.active = resetRequest == null;
            resetVotes.active = resetRequest == null;
        }

        @Override public void tick() {
            if (resetRequest != null && ++waitTicks >= 200) {
                resetRequest = null;
                status = text("unavailable");
                refresh();
            }
        }

        @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            super.renderBackground(context, mouseX, mouseY, delta);
            context.enableScissor(left() + 12, top() + 143, left() + panelWidth() - 12, top() + 158);
            context.drawCenteredTextWithShadow(textRenderer, status, width / 2, top() + 147, DetectiveTheme.MUTED);
            context.disableScissor();
        }
    }

    private static final class RegisterForm extends IdentityScreen {
        private String account = "";
        private String role = "";
        private String completionPrefix;
        private Text status = Text.empty();
        private TextFieldWidget accountField;
        private ButtonWidget submit;
        private boolean waiting;
        private int waitTicks;

        private RegisterForm(Screen parent) {
            super(parent, text("set"), 160);
        }

        @Override protected void init() {
            int innerWidth = panelWidth() - 24;
            accountField = field("account", account, 36, 38, innerWidth);
            var roleField = field("role", role, ROLE_MAX, 77, innerWidth);
            submit = button(text("register"), 12, 126, (innerWidth - 6) / 2, button -> submit());
            int backX = (innerWidth - 6) / 2 + 18;
            button(text("back"), backX, 126, panelWidth() - backX - 12, button -> close());
            accountField.setChangedListener(value -> {
                account = value;
                completionPrefix = null;
                refresh();
            });
            roleField.setChangedListener(value -> { role = value; refresh(); });
            setInitialFocus(accountField);
            refresh();
        }

        @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (!waiting && keyCode == GLFW.GLFW_KEY_TAB && modifiers == 0 && accountField.isFocused()
                && completeAccount()) return true;
            if (keyCode == GLFW.GLFW_KEY_TAB) completionPrefix = null;
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        private boolean completeAccount() {
            var network = client.getNetworkHandler();
            if (network == null) return false;
            String prefix = completionPrefix == null ? account.strip().toLowerCase(Locale.ROOT) : completionPrefix;
            var matches = network.getPlayerList().stream().map(entry -> entry.getProfile().getName())
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
            if (matches.isEmpty() || (matches.size() == 1 && matches.getFirst().equals(account))) return false;
            int next = completionPrefix == null ? 0 : (matches.indexOf(account) + 1) % matches.size();
            accountField.setText(matches.get(next));
            accountField.setCursorToEnd(false);
            completionPrefix = prefix;
            return true;
        }

        private TextFieldWidget field(String key, String current, int maxLength, int y, int width) {
            var field = new TextFieldWidget(textRenderer, left() + 12, top() + y, width, 20, text(key));
            field.setMaxLength(maxLength);
            field.setText(current);
            return addDrawableChild(field);
        }

        private void refresh() {
            submit.active = !waiting && !account.isBlank() && !role.isBlank();
        }

        private void submit() {
            waiting = true;
            waitTicks = 0;
            status = text("loading");
            refresh();
            ClientPlayNetworking.send(new Register(account, role));
        }

        private void receive(int statusCode) {
            if (!waiting) return;
            waiting = false;
            status = switch (statusCode) {
                case OK -> text("registered");
                case INVALID_ROLE -> text("invalid_role");
                case PLAYER_NOT_FOUND -> text("player_not_found");
                default -> text("unavailable");
            };
            refresh();
        }

        @Override public boolean shouldCloseOnEsc() { return !waiting; }

        @Override public void close() { if (!waiting) super.close(); }

        @Override public void tick() {
            if (waiting && ++waitTicks >= 200) receive(UNAVAILABLE);
        }

        @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            super.renderBackground(context, mouseX, mouseY, delta);
            context.drawTextWithShadow(textRenderer, text("account"), left() + 12, top() + 26, DetectiveTheme.INK);
            context.drawTextWithShadow(textRenderer, text("role"), left() + 12, top() + 65, DetectiveTheme.INK);
            context.enableScissor(left() + 12, top() + 100, left() + panelWidth() - 12, top() + 121);
            context.drawTextWithShadow(textRenderer, status, left() + 12, top() + 107, DetectiveTheme.MUTED);
            context.disableScissor();
        }
    }

    private static final class ListPage extends IdentityScreen {
        private final Screen parent;
        private final int kind;
        private final UUID subject;
        private List<Row> rows = List.of();
        private UUID request;
        private boolean more;
        private Row binding;
        private int waitTicks;
        private int pageIndex;
        private Text status = Text.empty();

        private ListPage(Screen parent, int kind, UUID subject, Text title) {
            super(parent, title, 161);
            this.parent = parent;
            this.kind = kind;
            this.subject = subject;
        }

        @Override protected void init() {
            if (request == null && binding == null) query(pageIndex);
            rebuild();
        }

        private void query(int index) {
            request = UUID.randomUUID();
            waitTicks = 0;
            rows = List.of();
            more = false;
            status = text("loading");
            ClientPlayNetworking.send(new Query(request, kind, subject, index));
        }

        private void onReset(int resetKind) {
            if (kind == BIND) {
                if (resetKind != RESET_IDENTITIES) return;
                if (parent instanceof MannequinScreen mannequin) mannequin.clearBindingLabel();
                binding = null;
            } else if (kind == VOTERS && resetKind == RESET_IDENTITIES) {
                close();
                return;
            }
            query(0);
            rebuild();
        }

        private void receive(Page page) {
            if (!page.request().equals(request)) return;
            request = null;
            pageIndex = page.index();
            more = page.more();
            rows = page.rows();
            status = page.status() != OK ? text("unavailable") : rows.isEmpty()
                ? text(kind == VOTERS ? "empty_voters" : "empty_identities") : Text.empty();
            rebuild();
        }

        private void receive(Notice notice) {
            if (kind != BIND || binding == null || !subject.equals(notice.token())) return;
            var chosen = binding;
            binding = null;
            if (notice.status() == OK && parent instanceof MannequinScreen mannequin) {
                mannequin.setBindingLabel(chosen.role());
                close();
            } else {
                status = text("unavailable");
                rebuild();
            }
        }

        private void rebuild() {
            clearChildren();
            int innerWidth = panelWidth() - 24;
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                var label = rowLabel(row);
                if (kind == VOTERS) continue;
                var rowButton = button(label, 12, 25 + i * 22, innerWidth, button -> select(row));
                rowButton.setTooltip(Tooltip.of(label));
                rowButton.active = binding == null;
            }
            var previous = button(Text.literal("<"), 12, 133, 22, button -> { query(pageIndex - 1); rebuild(); });
            var next = button(Text.literal(">"), panelWidth() - 34, 133, 22, button -> { query(pageIndex + 1); rebuild(); });
            previous.active = request == null && binding == null && pageIndex > 0;
            next.active = request == null && binding == null && more;
            int backWidth = Math.min(112, innerWidth - 52);
            button(text("back"), (panelWidth() - backWidth) / 2, 133, backWidth, button -> close()).active = binding == null;
        }

        private void select(Row row) {
            if (kind == TOTALS) {
                client.setScreen(new ListPage(this, VOTERS, row.player(), text("details", playerLabel(row))));
            } else if (kind == BIND && binding == null) {
                binding = row;
                waitTicks = 0;
                status = text("loading");
                ClientPlayNetworking.send(new Bind(subject, row.player()));
                rebuild();
            }
        }

        private static Text playerLabel(Row row) { return text("player_label", row.role(), row.account()); }

        private MutableText rowLabel(Row row) {
            if (kind == BIND) return playerLabel(row).copy();
            var label = text("vote_row", row.votes(), playerLabel(row)).copy();
            return kind == TOTALS ? label.formatted(row.votes() == 0 ? Formatting.GREEN : Formatting.RED) : label;
        }

        @Override public boolean shouldCloseOnEsc() { return binding == null; }

        @Override public void tick() {
            if ((request != null || binding != null) && ++waitTicks >= 200) {
                request = null;
                binding = null;
                status = text("unavailable");
                rebuild();
            }
        }

        @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            super.renderBackground(context, mouseX, mouseY, delta);
            if (kind == VOTERS) {
                int x = left() + 12;
                for (int i = 0; i < rows.size(); i++) {
                    int y = top() + 25 + i * 22;
                    DetectiveTheme.well(context, x, y, panelWidth() - 24, 19);
                    context.enableScissor(x + 5, y, x + panelWidth() - 29, y + 19);
                    context.drawTextWithShadow(textRenderer, rowLabel(rows.get(i)), x + 5, y + 5, DetectiveTheme.INK);
                    context.disableScissor();
                }
            }
            if (rows.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, status, width / 2, top() + 73, DetectiveTheme.MUTED);
            else if (!status.getString().isEmpty() && binding == null) {
                context.drawCenteredTextWithShadow(textRenderer, status, width / 2, top() + 123, 0xFFFF9090);
            }
        }
    }
}
