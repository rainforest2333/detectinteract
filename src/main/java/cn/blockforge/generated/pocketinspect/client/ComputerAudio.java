package cn.blockforge.generated.pocketinspect.client;

import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import net.sourceforge.jaad.aac.Decoder;
import net.sourceforge.jaad.aac.SampleBuffer;
import org.jcodec.common.Codec;
import org.jcodec.common.SeekableDemuxerTrack;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;

final class ComputerAudio implements AutoCloseable {
    private volatile boolean closed;
    private volatile Playback playback = new Playback(0, false, 0, 1);
    private final Thread worker;

    ComputerAudio(byte[] bytes) {
        worker = Thread.ofVirtual().name("detect-audio").start(() -> play(bytes));
    }

    void update(double time, boolean playing, float volume) {
        playback = new Playback(time, playing, playback.generation, volume);
    }

    void seek() {
        playback = new Playback(playback.time, false, playback.generation + 1, playback.volume);
    }

    private void play(byte[] bytes) {
        SourceDataLine line = null;
        try (var channel = ByteBufferSeekableByteChannel.readFromByteBuffer(ByteBuffer.wrap(bytes))) {
            SeekableDemuxerTrack track = null;
            for (var candidate : MP4Demuxer.createRawMP4Demuxer(channel).getAudioTracks()) {
                if (candidate.getMeta().getCodec() == Codec.AAC && candidate instanceof SeekableDemuxerTrack seekable) {
                    track = seekable;
                    break;
                }
            }
            if (track == null || track.getMeta().getCodecPrivate() == null) return;
            byte[] config = NIOUtils.toArray(track.getMeta().getCodecPrivate().duplicate());
            Decoder decoder = null;
            SampleBuffer pcm = new SampleBuffer();
            int generation = -1;
            float volume = -1;
            double nextTime = 0;
            boolean eof = false;
            while (!closed) {
                Playback state = playback;
                if (state.generation != generation) {
                    if (line != null) { line.stop(); line.flush(); }
                    if (!state.playing) { Thread.sleep(12); continue; }
                    track.seek(Math.clamp(state.time, 0, Math.max(0, track.getMeta().getTotalDuration() - 0.03)));
                    decoder = new Decoder(config);
                    generation = state.generation;
                    nextTime = state.time;
                    eof = false;
                }
                if (!state.playing) {
                    if (line != null && line.isRunning()) line.stop();
                    Thread.sleep(12);
                    continue;
                }
                if (line != null && !line.isRunning()) line.start();
                if (eof || nextTime > state.time + 0.045 || (line != null && line.available() < line.getBufferSize() / 2)) {
                    Thread.sleep(8);
                    continue;
                }
                var packet = track.nextFrame();
                if (packet == null) { eof = true; continue; }
                nextTime = packet.getPtsD() + packet.getDurationD();
                if (nextTime < state.time - 0.12) continue;
                decoder.decodeFrame(NIOUtils.toArray(packet.getData()), pcm);
                byte[] samples = pcm.getData();
                if (samples == null || samples.length == 0) continue;
                if (line == null) {
                    if (pcm.getChannels() < 1 || pcm.getChannels() > 2 || pcm.getBitsPerSample() != 16) return;
                    var format = new AudioFormat(pcm.getSampleRate(), 16, pcm.getChannels(), true, pcm.isBigEndian());
                    line = AudioSystem.getSourceDataLine(format);
                    line.open(format, Math.max(samples.length * 4, format.getFrameSize() * (int) (pcm.getSampleRate() * 0.085)));
                    line.start();
                }
                if (volume != state.volume) {
                    volume = state.volume;
                    if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        var gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
                        gain.setValue(Math.clamp((float) (20 * Math.log10(Math.max(0.0001, volume))), gain.getMinimum(), gain.getMaximum()));
                    }
                }
                if (volume > 0 && !closed && playback.playing && playback.generation == generation) line.write(samples, 0, samples.length);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
        } finally {
            if (line != null) {
                line.stop();
                line.flush();
                line.close();
            }
        }
    }

    @Override public void close() {
        closed = true;
        worker.interrupt();
    }

    private record Playback(double time, boolean playing, int generation, float volume) {}
}
