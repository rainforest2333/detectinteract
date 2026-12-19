package cn.blockforge.generated.pocketinspect.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets;
import net.minecraft.client.texture.NativeImage;

final class MannequinSkinImport {
    private static final int MAX_PNG_BYTES = 1024 * 1024;

    private MannequinSkinImport() {}

    static byte[] read(Path path) throws IOException {
        try (var stream = Files.newInputStream(path)) {
            byte[] png = stream.readNBytes(MAX_PNG_BYTES + 1);
            if (png.length < 33 || png.length > MAX_PNG_BYTES) throw new IOException("Invalid skin file size");
            var header = ByteBuffer.wrap(png);
            if (header.getLong() != 0x89504E470D0A1A0AL || header.getInt() != 13 || header.getInt() != 0x49484452) {
                throw new IOException("Expected a PNG skin");
            }
            int width = header.getInt();
            int height = header.getInt();
            if (width != 64 || (height != 64 && height != 32)) throw new IOException("Unsupported skin dimensions");
            try (var source = NativeImage.read(png); var skin = new NativeImage(64, 64, true)) {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) skin.setColor(x, y, source.getColor(x, y));
                }
                if (height == 32) {
                    clearLegacyHatIfOpaque(skin);
                    mirrorLimb(skin, 0, 16, 16, 48);
                    mirrorLimb(skin, 40, 16, 32, 48);
                }
                forceOpaque(skin, 0, 0, 32, 16);
                forceOpaque(skin, 0, 16, 64, 32);
                forceOpaque(skin, 16, 48, 48, 64);
                return pixels(skin);
            }
        }
    }

    private static void mirrorLimb(NativeImage skin, int sx, int sy, int tx, int ty) {
        copyMirrored(skin, sx + 4, sy, tx + 4, ty, 4, 4);
        copyMirrored(skin, sx + 8, sy, tx + 8, ty, 4, 4);
        copyMirrored(skin, sx + 8, sy + 4, tx, ty + 4, 4, 12);
        copyMirrored(skin, sx + 4, sy + 4, tx + 4, ty + 4, 4, 12);
        copyMirrored(skin, sx, sy + 4, tx + 8, ty + 4, 4, 12);
        copyMirrored(skin, sx + 12, sy + 4, tx + 12, ty + 4, 4, 12);
    }

    private static void copyMirrored(NativeImage skin, int sx, int sy, int tx, int ty, int width, int height) {
        skin.copyRect(sx, sy, tx - sx, ty - sy, width, height, true, false);
    }

    private static void clearLegacyHatIfOpaque(NativeImage skin) {
        for (int y = 0; y < 16; y++) {
            for (int x = 32; x < 64; x++) {
                if ((skin.getColor(x, y) >>> 24) < 128) return;
            }
        }
        skin.fillRect(32, 0, 32, 16, 0);
    }

    private static void forceOpaque(NativeImage skin, int left, int top, int right, int bottom) {
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) skin.setColor(x, y, skin.getColor(x, y) | 0xFF000000);
        }
    }

    private static byte[] pixels(NativeImage skin) {
        byte[] pixels = new byte[MannequinPackets.PIXEL_BYTES];
        int offset = 0;
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int rgba = skin.getColor(x, y);
                for (int channel = 0; channel < 4; channel++) pixels[offset++] = (byte) (rgba >>> (8 * channel));
            }
        }
        return pixels;
    }
}
