package io.github.gwsheridan.frontierunbound.progression;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.ExpansionMode;
import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ProgressFiles {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting()
        .registerTypeAdapter(ExpansionMode.class, new TypeAdapter<ExpansionMode>() {
            @Override
            public void write(JsonWriter writer, ExpansionMode mode) throws IOException {
                writer.value(mode.name());
            }

            @Override
            public ExpansionMode read(JsonReader reader) throws IOException {
                return ExpansionMode.valueOf(reader.nextString());
            }
        }).create();
    private static final long MAX_SETTINGS_BYTES = 4 * 1024 * 1024;

    private ProgressFiles() {
    }

    public static FrontierSettings readSettings(Path path) throws IOException {
        if (Files.size(path) > MAX_SETTINGS_BYTES) {
            throw new IOException("Frontier settings exceed 4 MiB");
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            return readSettings(reader);
        }
    }

    public static FrontierSettings readSettings(Reader reader) throws IOException {
        return read(reader, FrontierSettings.class);
    }

    public static void writeSettings(Path path, FrontierSettings settings) throws IOException {
        write(path, settings);
    }

    public static WorldProgress readWorld(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return read(reader, Snapshot.class).toWorld();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IOException("Invalid Frontier progression file", e);
        }
    }

    public static void writeWorld(Path path, WorldProgress progress) throws IOException {
        write(path, progress);
    }

    private static <T> T read(Reader reader, Class<T> type) throws IOException {
        try {
            T result = JSON.fromJson(reader, type);
            if (result == null) {
                throw new IOException("Empty Frontier JSON file");
            }
            return result;
        } catch (RuntimeException e) {
            throw new IOException("Invalid Frontier JSON file", e);
        }
    }

    private static void write(Path file, Object value) throws IOException {
        Path directory = file.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".frontier-", ".tmp");
        try {
            ByteBuffer data = StandardCharsets.UTF_8.encode(JSON.toJson(value) + "\n");
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                while (data.hasRemaining()) {
                    channel.write(data);
                }
                channel.force(true);
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private record Snapshot(int version, FrontierSettings settings, WorldProgress.Origin origin, Long earnedXp,
                            Long spendableXp, Integer milestone, Map<UUID, Long> contributions,
                            Set<String> claims, Map<String, Set<Long>> placedBlocks, TerritoryBounds bounds,
                            ChunkTerritory chunks, Map<String, DimensionProgress> dimensions, Set<String> upgrades,
                            int upgradeCatalogVersion, WorldProgress.FurnaceBudget furnaceBudget,
                            DifficultyHistory difficultyHistory, Map<String, Integer> challengeCounts, long siegeReadyAt,
                            TeamLedger teams, IndividualProgress individual, CompetitiveProgress competitive,
                            HybridProgress hybrid, PrestigeProgress prestige) {
        WorldProgress toWorld() {
            var worldSettings = upgradeCatalogVersion < WorldProgress.CURRENT_UPGRADE_CATALOG
                ? settings.migrateUpgradeCatalog(upgradeCatalogVersion) : settings;
            return new WorldProgress(version, worldSettings, origin, earnedXp, spendableXp, milestone, contributions,
                claims, placedBlocks, bounds, chunks, dimensions, upgrades, furnaceBudget, difficultyHistory, challengeCounts,
                siegeReadyAt, teams, individual, competitive, hybrid, prestige);
        }
    }
}
