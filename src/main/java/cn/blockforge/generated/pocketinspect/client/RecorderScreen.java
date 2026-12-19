package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.*;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

final class RecorderScreen extends Screen {
    private static final String KEY = "gui.pocket_inspect.recorder.";
    private final UUID session;
    private int volume = 100;
    private int speed = 100;
    private int sent;
    private int waitingTicks;
    private boolean importing;
    private boolean saving;
    private boolean ready;
    private boolean saved;
    private boolean expired;
    private byte[] pcm;
    private RecorderSound preview;
    private String filename = "";
    private Text status = text("drop");
    private ButtonWidget listenButton;
    private ButtonWidget saveButton;
    private SliderWidget volumeSlider;
    private SliderWidget speedSlider;

    RecorderScreen(UUID session) {
        super(Text.translatable("item.pocket_inspect.voice_recorder"));
        this.session = session;
    }

    @Override protected void init() {
        int left = width / 2 - 132;
        int top = height / 2 - 88;
        volumeSlider = addDrawableChild(new SettingSlider(left + 12, top + 90, true));
        speedSlider = addDrawableChild(new SettingSlider(left + 135, top + 90, false));
        listenButton = addDrawableChild(new DetectiveButton(left + 12, top + 118, 76, 20,
            text("preview"), button -> togglePreview()));
        saveButton = addDrawableChild(new DetectiveButton(left + 94, top + 118, 158, 20,
            text("save"), button -> save()));
        refreshButtons();
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        int left = width / 2 - 132;
        int top = height / 2 - 88;
        DetectiveTheme.panel(context, left, top, 264, 176);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top + 12, DetectiveTheme.INK);
        DetectiveTheme.well(context, left + 12, top + 30, 240, 52);
        Text line = pcm == null ? status : Text.literal(textRenderer.trimToWidth(filename, 224));
        context.drawCenteredTextWithShadow(textRenderer, line, width / 2, top + 44, DetectiveTheme.INK);
        Text detail = pcm == null ? text("formats", MAX_SECONDS)
            : text("duration", String.format(Locale.ROOT, "%.1f", pcm.length / (SAMPLE_RATE * 2.0)));
        context.drawCenteredTextWithShadow(textRenderer, detail, width / 2, top + 60, DetectiveTheme.MUTED);
        if (pcm != null) {
            context.drawCenteredTextWithShadow(textRenderer, status, width / 2, top + 150, DetectiveTheme.MUTED);
        }
    }

    @Override public void filesDragged(List<Path> paths) {
        if (pcm != null || importing || saving || expired) return;
        if (paths.size() != 1) {
            status = text("one_file");
            return;
        }
        Path path = paths.getFirst();
        var game = client;
        importing = true;
        status = text("importing");
        Thread.ofVirtual().name("detect-recorder-import").start(() -> {
            try {
                byte[] audio = RecorderImport.read(path);
                game.execute(() -> {
                    if (game.currentScreen != this) return;
                    importing = false;
                    pcm = audio;
                    filename = path.getFileName().toString();
                    status = text("confirm");
                    refreshButtons();
                });
            } catch (Exception error) {
                game.execute(() -> {
                    if (game.currentScreen != this) return;
                    importing = false;
                    status = error instanceof RecorderImport.TooLong ? text("too_long", MAX_SECONDS) : text("invalid_file");
                });
            }
        });
    }

    private void togglePreview() {
        if (preview != null) {
            stopPreview();
        } else if (pcm != null && volume > 0) {
            preview = new RecorderSound(pcm, volume, speed, null, 0, null);
            client.getSoundManager().play(preview);
            listenButton.setMessage(text("stop"));
        }
    }

    private void stopPreview() {
        if (preview != null) client.getSoundManager().stop(preview);
        preview = null;
        listenButton.setMessage(text("preview"));
    }

    private void save() {
        if (pcm == null || saving || expired) return;
        stopPreview();
        saving = true;
        waitingTicks = 0;
        status = text("sending", 0);
        refreshButtons();
        ClientPlayNetworking.send(new Configure(session, pcm.length, volume, speed));
    }

    void receive(Result result) {
        if (!session.equals(result.session())) return;
        switch (result.status()) {
            case READY -> ready = true;
            case SAVED -> {
                saved = true;
                close();
                if (client.player != null) client.player.sendMessage(text("saved"), true);
            }
            case INVALID, IO -> fail(result.status() == Status.IO ? "io" : "expired");
        }
    }

    private void fail(String reason) {
        expired = true;
        saving = false;
        stopPreview();
        status = text(reason);
        refreshButtons();
    }

    @Override public void tick() {
        if (preview != null && !client.getSoundManager().isPlaying(preview)) stopPreview();
        if (!saving) return;
        if (ready && sent < pcm.length) {
            for (int i = 0; i < CHUNKS_PER_TICK && sent < pcm.length; i++) {
                int end = Math.min(sent + CHUNK, pcm.length);
                ClientPlayNetworking.send(new Upload(session, Arrays.copyOfRange(pcm, sent, end)));
                sent = end;
            }
            status = text("sending", sent * 100 / pcm.length);
        } else if (++waitingTicks > 20 * 30) {
            fail("expired");
        }
    }

    private void refreshButtons() {
        listenButton.active = pcm != null && volume > 0 && !saving && !expired;
        saveButton.active = pcm != null && !saving && !expired;
        volumeSlider.active = !saving && !expired;
        speedSlider.active = !saving && !expired;
    }

    @Override public void removed() {
        stopPreview();
        if (!saved && ClientPlayNetworking.canSend(Cancel.ID)) ClientPlayNetworking.send(new Cancel(session));
    }

    @Override public boolean shouldPause() { return false; }

    private static Text text(String key, Object... args) { return Text.translatable(KEY + key, args); }

    private final class SettingSlider extends SliderWidget {
        private final boolean isVolume;

        SettingSlider(int x, int y, boolean isVolume) {
            super(x, y, 117, 20, Text.empty(), (isVolume ? volume : speed - 50) / 100.0);
            this.isVolume = isVolume;
            updateMessage();
        }

        @Override public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean highlighted = isHovered() || isFocused();
            DetectiveTheme.buttonFace(context, x, y, w, h, active, highlighted);
            int knob = x + 3 + (int) Math.round(value * (w - 7));
            context.fill(x + 3, y + h - 5, x + w - 3, y + h - 3, 0xFF30201B);
            context.fill(x + 3, y + h - 5, knob + 1, y + h - 3, active ? DetectiveTheme.EDGE : 0xFF665650);
            context.fill(knob, y + h - 6, knob + 2, y + h - 2, active ? DetectiveTheme.ACCENT : 0xFF8A7C72);
            DetectiveTheme.label(context, textRenderer, getMessage(), x, y, w, h - 4, active, highlighted);
        }

        @Override protected void updateMessage() {
            setMessage(text(isVolume ? "volume" : "speed", isVolume ? volume : speed));
        }

        @Override protected void applyValue() {
            int percent = (int) Math.round(value * 100);
            if (isVolume) volume = percent;
            else speed = percent + 50;
            stopPreview();
            refreshButtons();
        }
    }
}
