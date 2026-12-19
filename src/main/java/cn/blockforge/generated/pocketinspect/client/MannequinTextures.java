package cn.blockforge.generated.pocketinspect.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import cn.blockforge.generated.pocketinspect.DimdMod;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

final class MannequinTextures {
    private static final Map<UUID, Entry> TEXTURES = new HashMap<>();
    private static final long MAX_IDLE_NS = 60_000_000_000L;

    private MannequinTextures() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long now = System.nanoTime();
            TEXTURES.values().removeIf(entry -> {
                if (now - entry.lastUsed < MAX_IDLE_NS) return false;
                client.getTextureManager().destroyTexture(entry.id);
                return true;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            TEXTURES.values().forEach(entry -> client.getTextureManager().destroyTexture(entry.id));
            TEXTURES.clear();
        });
    }

    static Identifier get(UUID entityId, byte[] pixels) {
        if (pixels.length != MannequinPackets.PIXEL_BYTES) return null;
        long now = System.nanoTime();
        Entry cached = TEXTURES.get(entityId);
        if (cached != null && cached.pixels == pixels) {
            cached.lastUsed = now;
            return cached.id;
        }
        var manager = MinecraftClient.getInstance().getTextureManager();
        Identifier id = Identifier.of(DimdMod.MOD_ID, "dynamic/mannequin/" + entityId);
        var image = new NativeImage(64, 64, false);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int offset = (y * 64 + x) * 4;
                image.setColor(x, y, (pixels[offset] & 255) | ((pixels[offset + 1] & 255) << 8)
                    | ((pixels[offset + 2] & 255) << 16) | ((pixels[offset + 3] & 255) << 24));
            }
        }
        manager.registerTexture(id, new NativeImageBackedTexture(image));
        TEXTURES.put(entityId, new Entry(id, pixels, now));
        return id;
    }

    private static final class Entry {
        private final Identifier id;
        private final byte[] pixels;
        private long lastUsed;

        private Entry(Identifier id, byte[] pixels, long lastUsed) {
            this.id = id;
            this.pixels = pixels;
            this.lastUsed = lastUsed;
        }
    }
}
