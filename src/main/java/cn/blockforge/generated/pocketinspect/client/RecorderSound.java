package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.RANGE;
import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.SAMPLE_RATE;

import cn.blockforge.generated.pocketinspect.recorder.VoiceRecorder;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;

final class RecorderSound extends MovingSoundInstance {
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static final Sound STREAM = new Sound(FabricSoundInstance.EMPTY_SOUND,
        ConstantFloatProvider.create(1), ConstantFloatProvider.create(1),
        1, Sound.RegistrationType.FILE, true, false, RANGE);
    private static final WeightedSoundSet SET = new WeightedSoundSet(VoiceRecorder.ID, null);
    static { SET.add(STREAM); }

    private final byte[] pcm;
    private final ClientWorld world;
    private final int sourceId;
    private final UUID sourceUuid;

    RecorderSound(byte[] pcm, int volume, int speed, ClientWorld world, int sourceId, UUID sourceUuid) {
        super(SoundEvent.of(VoiceRecorder.ID), SoundCategory.PLAYERS, SoundInstance.createRandom());
        this.pcm = pcm;
        this.volume = volume / 100f;
        this.pitch = speed / 100f;
        this.world = world;
        this.sourceId = sourceId;
        this.sourceUuid = sourceUuid;
        var player = MinecraftClient.getInstance().player;
        relative = sourceUuid == null || (player != null && sourceUuid.equals(player.getUuid()));
        attenuationType = relative ? AttenuationType.NONE : AttenuationType.LINEAR;
        tick();
    }

    @Override public WeightedSoundSet getSoundSet(SoundManager manager) {
        sound = STREAM;
        return SET;
    }

    @Override public void tick() {
        if (sourceUuid == null) return;
        var client = MinecraftClient.getInstance();
        Entity source = client.world == world && world != null ? world.getEntityById(sourceId) : null;
        if (source == null || !source.isAlive() || !sourceUuid.equals(source.getUuid()) || client.player == null
            || source.squaredDistanceTo(client.player) > RANGE * RANGE) {
            setDone();
            return;
        }
        if (!relative) {
            x = source.getX();
            y = source.getEyeY();
            z = source.getZ();
        }
    }

    @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier location, boolean repeat) {
        return CompletableFuture.completedFuture(new AudioStream() {
            private int offset;
            private ByteBuffer buffer;

            @Override public AudioFormat getFormat() { return FORMAT; }
            @Override public ByteBuffer read(int size) {
                int length = Math.min(size, pcm.length - offset) & ~1;
                if (length == 0) return null;
                if (buffer == null || buffer.capacity() < length) buffer = ByteBuffer.allocateDirect(length);
                buffer.clear();
                buffer.put(pcm, offset, length).flip();
                offset += length;
                return buffer;
            }
            @Override public void close() { buffer = null; }
        });
    }
}
