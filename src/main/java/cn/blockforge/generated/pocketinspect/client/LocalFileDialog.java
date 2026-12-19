package cn.blockforge.generated.pocketinspect.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.text.Text;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

final class LocalFileDialog {
    private LocalFileDialog() {}

    static List<Path> open(Text title, String description, boolean multiple, String... patterns) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filters = stack.mallocPointer(patterns.length);
            for (String pattern : patterns) filters.put(stack.UTF8(pattern));
            filters.flip();
            String chosen = TinyFileDialogs.tinyfd_openFileDialog(title.getString(), "", filters, description, multiple);
            if (chosen == null || chosen.isEmpty()) return List.of();
            if (!multiple || chosen.indexOf('|') < 0) return List.of(Path.of(chosen));
            // TinyFD separates multiple paths with '|', which is also legal in Unix filenames.
            if (File.separatorChar == '/' && Files.isRegularFile(Path.of(chosen))) return List.of(Path.of(chosen));
            return Arrays.stream(chosen.split("\\|"))
                .filter(path -> !path.isEmpty()).map(Path::of).toList();
        }
    }
}
