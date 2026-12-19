package cn.blockforge.generated.pocketinspect.computer;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ComputerFiles {
    public static final UUID ROOT = new UUID(0, 0);
    public static final int MAX_FILES = 160;
    public static final int MAX_NAME = 64;
    public static final int MAX_MEDIA = 32 * 1024 * 1024;
    public static final long MAX_DISK = 256L * 1024 * 1024;
    public static final int CHUNK = 24 * 1024;
    public static final int CHUNKS_PER_TICK = 8;

    private ComputerFiles() {}

    public record Entry(UUID id, UUID parent, String name, Kind kind, int size) {}
    public record Desktop(boolean locked, boolean hasPin, List<Entry> entries) {}

    public enum Kind {
        FOLDER, IMAGE, VIDEO;

        public static Kind fromName(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".bmp")) {
                return IMAGE;
            }
            if (lower.endsWith(".mp4") || lower.endsWith(".mov")) return VIDEO;
            return null;
        }
    }

    public static String cleanName(String value) {
        String name = value.strip();
        if (name.isEmpty() || name.length() > MAX_NAME || name.equals(".") || name.equals("..")
            || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.chars().anyMatch(Character::isISOControl)) {
            return null;
        }
        return name;
    }

    public static boolean validPin(String pin) {
        return pin.length() >= 4 && pin.length() <= 8 && pin.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
