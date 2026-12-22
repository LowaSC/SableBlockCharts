package lowa.charts;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Keeps the file format used by 0.1.3 and 0.1.4. */
record Options(boolean enabled, boolean showCovered) {
    static final Options DEFAULT = new Options(true, false);

    static Options load(Path path) throws IOException {
        if (Files.notExists(path)) return DEFAULT;
        Properties values = new Properties();
        try (var stream = Files.newInputStream(path)) {
            values.load(stream);
        }
        return new Options(flag(values, "enabled", true), flag(values, "showCovered", false));
    }

    private static boolean flag(Properties values, String name, boolean fallback) {
        String value = values.getProperty(name, "").trim();
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    void save(Path path) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, "sablecharts-", ".tmp");
        try {
            Files.writeString(temp, "# Sable Block Charts\nenabled=" + enabled
                    + "\nshowCovered=" + showCovered + "\n");
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    Options toggle(int index) {
        return switch (index) {
            case 0 -> new Options(!enabled, showCovered);
            case 1 -> new Options(enabled, !showCovered);
            default -> this;
        };
    }

    boolean active(int index) {
        return index == 0 ? enabled : showCovered;
    }
}
