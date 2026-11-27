package io.github.gwsheridan.frontierunbound.client;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

record OverlaySettings(boolean enabled, int scale, int horizontal, int vertical) {
    static final int MIN_SCALE = 50;
    static final int MAX_SCALE = 200;
    private static final Gson JSON = new Gson();
    private static final Logger LOGGER = LoggerFactory.getLogger("frontierunbound");
    private static final Map<Kind, OverlaySettings> SAVED = new EnumMap<>(Kind.class);

    OverlaySettings {
        scale = scale == 0 ? 100 : Math.clamp(scale, MIN_SCALE, MAX_SCALE);
        horizontal = Math.clamp(horizontal, 0, 100);
        vertical = Math.clamp(vertical, 0, 100);
    }

    static OverlaySettings current(Kind kind) {
        return SAVED.computeIfAbsent(kind, OverlaySettings::load);
    }

    private static OverlaySettings load(Kind kind) {
        Path file = file(kind);
        if (Files.isRegularFile(file)) {
            try (var reader = Files.newBufferedReader(file)) {
                var restored = JSON.fromJson(reader, OverlaySettings.class);
                if (restored != null) {
                    return restored;
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Could not read Frontier overlay settings at {}", file, e);
            }
        }
        return kind.defaults();
    }

    void save(Kind kind) throws IOException {
        Path file = file(kind);
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), ".frontier-overlay-", ".json");
        try {
            Files.writeString(temp, JSON.toJson(this) + "\n");
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            SAVED.put(kind, this);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Path file(Kind kind) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(kind.file);
    }

    enum Kind {
        NOTIFICATIONS("frontierunbound-client.json", true, 0),
        HUD("frontierunbound-hud.json", false, 100);

        final String file;
        private final boolean enabled;
        private final int horizontal;

        Kind(String file, boolean enabled, int horizontal) {
            this.file = file;
            this.enabled = enabled;
            this.horizontal = horizontal;
        }

        OverlaySettings defaults() {
            return new OverlaySettings(enabled, 100, horizontal, 0);
        }
    }
}
