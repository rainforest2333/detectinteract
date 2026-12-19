package cn.blockforge.generated.pocketinspect.client;

import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Entry;
import cn.blockforge.generated.pocketinspect.computer.ComputerFiles.Kind;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.regex.Pattern;

final class ComputerExports {
    private static final Pattern INVALID_FILENAME = Pattern.compile("[<>:\"/\\\\|?*\\p{Cntrl}]");
    private static final Pattern RESERVED_FILENAME = Pattern.compile(
        "(?i)(CON|PRN|AUX|NUL|CONIN\\$|CONOUT\\$|COM[1-9¹²³]|LPT[1-9¹²³])(?: *\\..*)?");

    private ComputerExports() {}

    static Path save(Path gameDirectory, String version, Entry file, byte[] data) throws IOException {
        Path directory = versionDirectory(gameDirectory, version);
        Path record = ensureDirectory(directory.resolve("record"));
        Path pictures = ensureDirectory(record.resolve("picture"));
        Path videos = ensureDirectory(record.resolve("video"));
        Path destination = file.kind() == Kind.VIDEO ? videos : pictures;

        String originalName = file.name();
        boolean matchingExtension = Kind.fromName(originalName) == file.kind();
        int extensionStart = matchingExtension ? originalName.lastIndexOf('.') : originalName.length();
        String extension = matchingExtension ? originalName.substring(extensionStart) : defaultExtension(file.kind(), data);
        String stem = INVALID_FILENAME.matcher(originalName.substring(0, extensionStart)).replaceAll("_")
            .strip().replaceFirst("[. ]+$", "");
        if (stem.isEmpty()) stem = file.kind() == Kind.VIDEO ? "video" : "picture";
        if (RESERVED_FILENAME.matcher(stem).matches()) stem = "_" + stem;

        for (int number = 1; number < 10_000; number++) {
            String suffix = number == 1 ? "" : " (" + number + ")";
            Path target = destination.resolve(stem + suffix + extension);
            OutputStream output;
            try {
                output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException e) {
                continue;
            }
            try (output) {
                output.write(data);
            } catch (IOException e) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException cleanupError) {
                    e.addSuppressed(cleanupError);
                }
                throw e;
            }
            return directory.relativize(target);
        }
        throw new IOException("No available filename in " + destination);
    }

    private static Path versionDirectory(Path gameDirectory, String version) throws IOException {
        Path game = gameDirectory.toAbsolutePath().normalize();
        // Launchers can run directly in an isolated instance or share one game directory.
        Path parent = game.getParent();
        if (parent != null && parent.endsWith("versions")) return game;
        Path versions = game.resolve("versions");
        if (version == null || version.isBlank() || INVALID_FILENAME.matcher(version).find()) return game;
        Path directory = versions.resolve(version).normalize();
        return versions.equals(directory.getParent()) && Files.isDirectory(directory) ? directory : game;
    }

    private static Path ensureDirectory(Path directory) throws IOException {
        try {
            return Files.createDirectory(directory);
        } catch (FileAlreadyExistsException e) {
            if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return directory;
            throw e;
        }
    }

    // Older computer files can be renamed without an extension. Recover it from the file header.
    private static String defaultExtension(Kind kind, byte[] data) {
        if (kind == Kind.VIDEO) {
            return data.length >= 12 && data[8] == 'q' && data[9] == 't' && data[10] == ' ' && data[11] == ' '
                ? ".mov" : ".mp4";
        }
        if (data.length >= 2 && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8) return ".jpg";
        if (data.length >= 2 && data[0] == 'B' && data[1] == 'M') return ".bmp";
        return ".png";
    }
}
