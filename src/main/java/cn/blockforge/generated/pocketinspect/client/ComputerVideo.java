package cn.blockforge.generated.pocketinspect.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.jcodec.api.FrameGrab;
import org.jcodec.api.PictureWithMetadata;
import org.jcodec.common.Codec;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;
import org.jcodec.scale.ColorUtil;

final class ComputerVideo implements AutoCloseable {
    record Frame(double time, int width, int height, byte[] rgb) {}
    private record Request(int generation, double time) {}
    private record Ready(int generation, Frame frame) {}
    private final ArrayBlockingQueue<Ready> frames = new ArrayBlockingQueue<>(3);
    private final Thread worker;
    private volatile Request request = new Request(0, 0);
    private volatile boolean playing;
    private volatile boolean closed;
    private volatile boolean failed;
    private volatile double duration;
    private volatile boolean exhausted;

    ComputerVideo(byte[] data) {
        worker = Thread.ofVirtual().name("detect-video").start(() -> decode(data));
    }

    double duration() { return duration; }
    boolean failed() { return failed; }
    boolean exhausted() { return exhausted && frames.isEmpty(); }
    void playing(boolean value) { playing = value; }
    boolean playing() { return playing; }

    void seek(double time) {
        request = new Request(request.generation + 1, Math.max(0, Math.min(time, Math.max(0, duration - 0.05))));
        frames.clear();
        exhausted = false;
    }

    Frame take(double time, boolean forceFirst) {
        Frame result = null;
        Ready head;
        while ((head = frames.peek()) != null) {
            if (head.generation != request.generation) { frames.poll(); continue; }
            if (head.frame.time > time + 0.015 && (!forceFirst || result != null)) break;
            frames.poll();
            result = head.frame;
        }
        return result;
    }

    private void decode(byte[] data) {
        try (var check = ByteBufferSeekableByteChannel.readFromByteBuffer(ByteBuffer.wrap(data));
             var channel = ByteBufferSeekableByteChannel.readFromByteBuffer(ByteBuffer.wrap(data))) {
            var track = MP4Demuxer.createMP4Demuxer(check).getVideoTrack();
            if (track == null || track.getMeta().getCodec() != Codec.H264) throw new IOException("Expected H.264 video");
            var size = track.getMeta().getVideoCodecMeta().getSize();
            if (size.getWidth() < 1 || size.getHeight() < 1 || size.getWidth() > 4096 || size.getHeight() > 4096
                || (long) size.getWidth() * size.getHeight() > 8_900_000) throw new IOException("Unsupported video size");
            FrameGrab decoder = FrameGrab.createFrameGrab(channel);
            duration = track.getMeta().getTotalDuration();
            int generation = -1;
            boolean end = false;
            boolean first = true;
            var reorder = new PriorityQueue<Frame>(Comparator.comparingDouble(Frame::time));
            while (!closed) {
                Request next = request;
                if (next.generation != generation) {
                    if (next.time > 0 || generation >= 0) decoder.seekToSecondPrecise(next.time);
                    generation = next.generation;
                    end = false;
                    first = true;
                    reorder.clear();
                }
                if (end && reorder.isEmpty()) exhausted = true;
                if ((!first && !playing) || exhausted || frames.remainingCapacity() == 0) {
                    Thread.sleep(12);
                    continue;
                }
                while (!end && reorder.size() < 4 && next == request && !closed) {
                    PictureWithMetadata decoded = decoder.getNativeFrameWithMetadata();
                    if (decoded == null) end = true;
                    else reorder.add(convert(decoded));
                }
                if (next != request) continue;
                Frame frame = reorder.poll();
                if (frame != null) {
                    frames.offer(new Ready(generation, frame), 20, TimeUnit.MILLISECONDS);
                    first = false;
                } else if (end) {
                    exhausted = true;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception | LinkageError e) {
            if (!closed) failed = true;
        }
    }

    private static Frame convert(PictureWithMetadata decoded) throws IOException {
        Picture picture = decoded.getPicture();
        int width = picture.getWidth(), height = picture.getHeight();
        if (width < 1 || height < 1 || width > 4096 || height > 4096 || (long) width * height > 8_900_000) {
            throw new IOException("Unsupported video frame size");
        }
        Picture rgb = picture;
        if (picture.getColor() != ColorSpace.RGB) {
            var transform = ColorUtil.getTransform(picture.getColor(), ColorSpace.RGB);
            if (transform == null) throw new IOException("Unsupported video color format");
            rgb = Picture.create(width, height, ColorSpace.RGB);
            rgb.setCrop(picture.getCrop());
            transform.transform(picture, rgb);
        }
        Picture cropped = rgb.cropped();
        return new Frame(decoded.getTimestamp(), cropped.getWidth(), cropped.getHeight(), cropped.getPlaneData(0).clone());
    }

    @Override public void close() {
        closed = true;
        worker.interrupt();
        frames.clear();
    }
}
