package io.github.gwsheridan.frontierunbound.client;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

record NotificationSettings(boolean enabled, int scale, int horizontal, int vertical) {
    static final NotificationSettings DEFAULT = new NotificationSettings(true, 100, 0, 0);
    static final int MIN_SCALE = 50;
    static final int MAX_SCALE = 200;
    private static final Gson JSON = new Gson();
    private static final Logger LOGGER = LoggerFactory.getLogger("frontierunbound");
    private static NotificationSettings saved;

    NotificationSettings {
        scale = scale == 0 ? DEFAULT.scale : Math.clamp(scale, MIN_SCALE, MAX_SCALE);
        horizontal = Math.clamp(horizontal, 0, 100);
        vertical = Math.clamp(vertical, 0, 100);
    }

    static NotificationSettings current() {
        if (saved == null) {
            Path file = file();
            saved = DEFAULT;
            if (Files.isRegularFile(file)) {
                try (var reader = Files.newBufferedReader(file)) {
                    var restored = JSON.fromJson(reader, NotificationSettings.class);
                    if (restored != null) {
                        saved = restored;
                    }
                } catch (IOException | RuntimeException e) {
                    LOGGER.warn("Could not read Frontier notification settings", e);
                }
            }
        }
        return saved;
    }

    void save() throws IOException {
        Path file = file();
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), ".frontier-notifications-", ".json");
        try {
            Files.writeString(temp, JSON.toJson(this) + "\n");
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            saved = this;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("frontierunbound-client.json");
    }
}
