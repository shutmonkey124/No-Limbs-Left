package fr.nolimbsleft.config;

import com.mojang.logging.LogUtils;
import fr.nolimbsleft.NoLimbsLeft;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * One small settings file of the mod, {@code config/<name>.properties}: written with its defaults and
 * their documentation the first time it is read, read again whenever it changes on disk (looked at no
 * more than once a second), so an edit applies without restarting. A missing or malformed value keeps
 * its default (logged); a setting the file does not have yet is added at its end. Each side has its
 * own file ({@code client.ClientConfig}, {@code server.ServerConfig}). The settings screen writes the
 * same files ({@link #set}), from the client's thread: an instance may be used from several threads.
 */
public final class ConfigFile {

    private static final Logger LOG = LogUtils.getLogger();
    private static final long CHECK_INTERVAL_MILLIS = 1000;

    private final String fileName;
    private final String description;
    private final Map<String, Setting> settings = new LinkedHashMap<>();
    private final Properties values = new Properties();
    private long lastCheck;
    private long lastModified = Long.MIN_VALUE;

    private record Setting(String defaultValue, String documentation) {}

    /** @param description the file's first comment line: what it is */
    public ConfigFile(String name, String description) {
        this.fileName = name + ".properties";
        this.description = description;
    }

    /** Declares a setting, its default and one line saying what it does and what it takes. */
    public ConfigFile define(String key, String defaultValue, String documentation) {
        settings.put(key, new Setting(defaultValue, documentation));
        return this;
    }

    public synchronized boolean getBoolean(String key) {
        String value = get(key).trim().toLowerCase(Locale.ROOT);
        if (value.equals("true") || value.equals("false")) return value.equals("true");
        return invalid(key, value).equals("true");
    }

    public synchronized int getInt(String key, int min, int max) {
        String value = get(key).trim();
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException ignored) {
            // Falls back to the default below.
        }
        return Integer.parseInt(invalid(key, value + " (from " + min + " to " + max + ")"));
    }

    /**
     * Sets a setting, in effect at once: its line in the file is rewritten in place, every other line
     * (documentation, other settings, the user's own comments) kept as it is.
     */
    public synchronized void set(String key, String value) {
        Setting setting = settings.get(key);
        if (setting == null) throw new IllegalArgumentException("Unknown setting " + key + " in " + fileName);
        Path file = file();
        try {
            if (!Files.exists(file)) writeDefaults(file);
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (key.equals(keyOf(lines.get(i)))) {
                    lines.set(i, key + "=" + value);
                    found = true;
                }
            }
            StringBuilder text = new StringBuilder();
            for (String line : lines) text.append(line).append('\n');
            if (!found) text.append(entry(key, setting.documentation(), value));
            Files.writeString(file, text, StandardCharsets.UTF_8);
            lastModified = Long.MIN_VALUE;
            lastCheck = 0;
            refresh();
        } catch (IOException e) {
            LOG.warn("Could not write {} to {}", key, file, e);
        }
    }

    /** The key a line of the file sets, or an empty string for a comment or a blank line. */
    private static String keyOf(String line) {
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) return "";
        int end = 0;
        while (end < trimmed.length() && "=: \t".indexOf(trimmed.charAt(end)) < 0) end++;
        return trimmed.substring(0, end);
    }

    private String get(String key) {
        refresh();
        return values.getProperty(key, settings.get(key).defaultValue());
    }

    private String invalid(String key, String value) {
        String fallback = settings.get(key).defaultValue();
        LOG.warn("Invalid value {} for {} in {}, using {}", value, key, fileName, fallback);
        values.setProperty(key, fallback);
        return fallback;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < CHECK_INTERVAL_MILLIS) return;
        lastCheck = now;
        Path file = file();
        try {
            if (!Files.exists(file)) writeDefaults(file);
            long modified = Files.getLastModifiedTime(file).toMillis();
            if (modified == lastModified) return;
            lastModified = modified;
            values.clear();
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(reader);
            }
            appendMissing(file);
            LOG.info("Read {}", file);
        } catch (IOException e) {
            LOG.warn("Could not read {}, using the defaults", file, e);
        }
    }

    private Path file() {
        return NoLimbsLeft.configDirectory().resolve(fileName);
    }

    /** Settings added since the file was written go at its end, with their defaults and documentation. */
    private void appendMissing(Path file) throws IOException {
        StringBuilder missing = new StringBuilder();
        for (Map.Entry<String, Setting> entry : settings.entrySet()) {
            if (!values.containsKey(entry.getKey())) missing.append(entry(entry.getKey(), entry.getValue()));
        }
        if (missing.isEmpty()) return;
        Files.writeString(file, missing, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        lastModified = Files.getLastModifiedTime(file).toMillis();
    }

    private static String entry(String key, Setting setting) {
        return entry(key, setting.documentation(), setting.defaultValue());
    }

    private static String entry(String key, String documentation, String value) {
        return "\n# " + documentation + "\n" + key + "=" + value + "\n";
    }

    private void writeDefaults(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("# " + description + "\n");
            writer.write("# Edits apply within a second, without restarting.\n");
            for (Map.Entry<String, Setting> entry : settings.entrySet()) writer.write(entry(entry.getKey(), entry.getValue()));
        }
    }
}
