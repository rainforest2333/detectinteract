package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

final class ComputerMedia implements AutoCloseable {
    private static final int TILE_SIZE = 1024;
    private final MinecraftClient client;
    private final Kind kind;
    private final List<Tile> tiles = new ArrayList<>();
    private BufferedImage picture;
    private NativeImageBackedTexture videoTexture;
    private Identifier videoId;
    private ComputerVideo video;
    private ComputerAudio audio;
    private ComputerVideo.Frame frame;
    private double position;
    private long lastTick;
    private boolean imageFailed;
    private boolean waitingForFrame = true;
    private boolean closed;

    ComputerMedia(MinecraftClient client, Kind kind, byte[] data) {
        this.client = client;
        this.kind = kind;
        if (video()) {
            video = new ComputerVideo(data);
            audio = new ComputerAudio(data);
        } else decodeImage(data);
    }

    boolean video() { return kind == Kind.VIDEO; }
    boolean failed() { return video() ? video == null || video.failed() : imageFailed; }
    int width() { return video() ? frame == null ? 0 : frame.width() : picture == null ? 0 : picture.getWidth(); }
    int height() { return video() ? frame == null ? 0 : frame.height() : picture == null ? 0 : picture.getHeight(); }
    boolean playing() { return video != null && video.playing(); }
    double position() { return position; }
    double duration() { return video == null ? 0 : video.duration(); }
    double fraction() { return duration() <= 0 ? 0 : Math.clamp(position / duration(), 0, 1); }

    private void decodeImage(byte[] data) {
        Thread.ofVirtual().name("detect-image").start(() -> {
            BufferedImage result = null;
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw new IOException("Unsupported image format");
                var reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || width > 65_536 || height > 65_536 || (long) width * height > 24_000_000) {
                        throw new IOException("Unsupported image size");
                    }
                    result = reader.read(0);
                } finally {
                    reader.dispose();
                }
            } catch (IOException | RuntimeException e) {
                DimdMod.LOGGER.debug("Computer image could not be decoded", e);
            }
            BufferedImage decoded = result;
            client.execute(() -> {
                if (closed) return;
                if (decoded == null) { imageFailed = true; return; }
                picture = decoded;
                for (int y = 0; y < height(); y += TILE_SIZE) {
                    for (int x = 0; x < width(); x += TILE_SIZE) {
                        tiles.add(new Tile(x, y, Math.min(TILE_SIZE, width() - x), Math.min(TILE_SIZE, height() - y)));
                    }
                }
            });
        });
    }

    void draw(DrawContext context, double x, double y, double scale, int left, int top, int right, int bottom) {
        if (video()) {
            if (videoId != null && frame != null) {
                drawTexture(context, videoId, (int) Math.round(x), (int) Math.round(y),
                    (int) Math.round(width() * scale), (int) Math.round(height() * scale), width(), height());
            }
            return;
        }
        int uploads = 0;
        for (Tile tile : tiles) {
            int x0 = (int) Math.round(x + tile.x * scale);
            int y0 = (int) Math.round(y + tile.y * scale);
            int x1 = (int) Math.round(x + (tile.x + tile.width) * scale);
            int y1 = (int) Math.round(y + (tile.y + tile.height) * scale);
            if (x1 <= left || x0 >= right || y1 <= top || y0 >= bottom || x1 <= x0 || y1 <= y0) continue;
            if (tile.id == null) {
                if (uploads++ >= 2) continue;
                var nativeTile = new NativeImage(tile.width, tile.height, false);
                int[] pixels = picture.getRGB(tile.x, tile.y, tile.width, tile.height, null, 0, tile.width);
                for (int row = 0; row < tile.height; row++) {
                    for (int column = 0; column < tile.width; column++) {
                        nativeTile.setColor(column, row, swapRedBlue(pixels[row * tile.width + column]));
                    }
                }
                tile.id = register(new NativeImageBackedTexture(nativeTile));
            }
            drawTexture(context, tile.id, x0, y0, x1 - x0, y1 - y0, tile.width, tile.height);
        }
    }

    private static void drawTexture(DrawContext context, Identifier id, int x, int y, int width, int height, int originalWidth, int originalHeight) {
        context.drawTexture(id, x, y, Math.max(1, width), Math.max(1, height), 0f, 0f,
            originalWidth, originalHeight, originalWidth, originalHeight);
    }

    void tick() {
        if (video == null || video.failed()) return;
        long now = System.nanoTime();
        double elapsed = lastTick == 0 ? 0 : Math.min(0.15, (now - lastTick) / 1_000_000_000.0);
        lastTick = now;
        if (video.playing() && !waitingForFrame) position = Math.min(duration(), position + elapsed);
        ComputerVideo.Frame next = video.take(position, waitingForFrame);
        if (next != null) {
            frame = next;
            waitingForFrame = false;
            position = Math.max(position, next.time());
            updateVideoTexture(next);
        }
        if (video.exhausted() && position >= duration()) video.playing(false);
        audio.update(position, video.playing() && !waitingForFrame, client.options.getSoundVolume(net.minecraft.sound.SoundCategory.MASTER));
    }

    private void updateVideoTexture(ComputerVideo.Frame next) {
        if (videoTexture == null || videoTexture.getImage().getWidth() != next.width() || videoTexture.getImage().getHeight() != next.height()) {
            if (videoId != null) client.getTextureManager().destroyTexture(videoId);
            videoTexture = new NativeImageBackedTexture(new NativeImage(next.width(), next.height(), false));
            videoId = register(videoTexture);
        }
        NativeImage image = videoTexture.getImage();
        byte[] rgb = next.rgb();
        int index = 0;
        for (int y = 0; y < next.height(); y++) {
            for (int x = 0; x < next.width(); x++) {
                int red = rgb[index++] + 128;
                int green = rgb[index++] + 128;
                int blue = rgb[index++] + 128;
                image.setColor(x, y, 0xff000000 | blue << 16 | green << 8 | red);
            }
        }
        videoTexture.upload();
    }

    private Identifier register(NativeImageBackedTexture texture) {
        Identifier id = Identifier.of(DimdMod.MOD_ID, "computer/" + UUID.randomUUID());
        texture.setFilter(false, false);
        client.getTextureManager().registerTexture(id, texture);
        return id;
    }

    private static int swapRedBlue(int argb) {
        return (argb & 0xff00ff00) | ((argb & 0xff) << 16) | ((argb >>> 16) & 0xff);
    }

    void toggle() {
        if (video == null || video.failed()) return;
        if (!video.playing() && position >= duration() && duration() > 0) seek(0);
        video.playing(!video.playing());
        lastTick = System.nanoTime();
    }

    void seek(double fraction) {
        if (video == null || duration() <= 0) return;
        position = Math.clamp(fraction * duration(), 0, duration());
        video.seek(position);
        audio.seek();
        waitingForFrame = true;
        lastTick = System.nanoTime();
    }

    @Override public void close() {
        closed = true;
        if (video != null) video.close();
        if (audio != null) audio.close();
        video = null;
        audio = null;
        if (videoId != null) client.getTextureManager().destroyTexture(videoId);
        for (Tile tile : tiles) if (tile.id != null) client.getTextureManager().destroyTexture(tile.id);
        tiles.clear();
        frame = null;
        videoTexture = null;
        picture = null;
    }

    private static final class Tile {
        final int x, y, width, height;
        Identifier id;

        Tile(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
