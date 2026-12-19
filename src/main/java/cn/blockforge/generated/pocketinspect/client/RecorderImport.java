package cn.blockforge.generated.pocketinspect.client;

import static cn.blockforge.generated.pocketinspect.recorder.RecorderPackets.*;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sound.OggAudioStream;

final class RecorderImport {
    private static final long MAX_FILE_BYTES = 32L * 1024 * 1024;

    private RecorderImport() {}

    static byte[] read(Path path) throws Exception {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_FILE_BYTES) throw new IOException("Invalid audio file size");
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        try (var input = new BufferedInputStream(Files.newInputStream(path))) {
            byte[] bytes;
            if (name.endsWith(".mp3")) bytes = mp3(input);
            else if (name.endsWith(".ogg")) bytes = ogg(input);
            else if (name.endsWith(".wav")) bytes = wav(input);
            else throw new IOException("Unsupported audio file type");
            if (!validSize(bytes.length)) throw new IOException("Empty audio");
            return bytes;
        }
    }

    private static byte[] wav(InputStream input) throws Exception {
        try (var source = AudioSystem.getAudioInputStream(input)) {
            var format = source.getFormat();
            var output = new Mixer(format);
            var pcmFormat = new AudioFormat(format.getSampleRate(), 16, format.getChannels(), true, false);
            try (var pcm = AudioSystem.getAudioInputStream(pcmFormat, source)) {
                byte[] buffer = new byte[4096];
                for (int length; (length = pcm.read(buffer)) > 0;) {
                    for (int i = 0; i < length; i += 2) {
                        output.sample((short) ((buffer[i] & 255) | (buffer[i + 1] << 8)));
                    }
                }
            }
            return output.bytes();
        }
    }

    private static byte[] ogg(InputStream input) throws Exception {
        try (var stream = new OggAudioStream(input)) {
            var output = new Mixer(stream.getFormat());
            while (stream.read(sample -> output.sample(Math.round(Math.clamp(sample, -1, 1) * Short.MAX_VALUE)))) {
            }
            return output.bytes();
        }
    }

    private static byte[] mp3(InputStream input) throws Exception {
        var stream = new Bitstream(input);
        var decoder = new Decoder();
        Mixer output = null;
        try {
            for (var frame = stream.readFrame(); frame != null; frame = stream.readFrame()) {
                try {
                    var pcm = (SampleBuffer) decoder.decodeFrame(frame, stream);
                    if (output == null) {
                        output = new Mixer(new AudioFormat(pcm.getSampleFrequency(), 16, pcm.getChannelCount(), true, false));
                    }
                    if (output.channels != pcm.getChannelCount() || output.rate != pcm.getSampleFrequency()) {
                        throw new IOException("MP3 format changes inside the file");
                    }
                    short[] samples = pcm.getBuffer();
                    for (int i = 0; i < pcm.getBufferLength(); i++) output.sample(samples[i]);
                } finally {
                    stream.closeFrame();
                }
            }
        } finally {
            stream.close();
        }
        return output == null ? new byte[0] : output.bytes();
    }

    private static final class Mixer {
        private final int rate;
        private final int channels;
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();
        private int channel;
        private int frameSum;
        private int phase;
        private long bucket;

        Mixer(AudioFormat format) throws IOException {
            rate = Math.round(format.getSampleRate());
            channels = format.getChannels();
            if (rate < 8000 || rate > 192000 || channels < 1 || channels > 2) {
                throw new IOException("Unsupported audio format");
            }
        }

        void sample(int value) {
            frameSum += value;
            if (++channel < channels) return;
            int mono = frameSum / channels;
            channel = 0;
            frameSum = 0;

            int left = SAMPLE_RATE;
            while (left > 0) {
                int part = Math.min(rate - phase, left);
                bucket += (long) part * mono;
                phase += part;
                left -= part;
                if (phase == rate) {
                    if (output.size() >= MAX_BYTES) throw new TooLong();
                    int mixed = (int) (bucket / rate);
                    output.write(mixed & 255);
                    output.write((mixed >> 8) & 255);
                    bucket = 0;
                    phase = 0;
                }
            }
        }

        byte[] bytes() { return output.toByteArray(); }
    }

    static final class TooLong extends RuntimeException {}
}
