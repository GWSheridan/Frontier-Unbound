package io.github.gwsheridan.frontierunbound.progression;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.ExpansionMode;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Milestone;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.RewardRule;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition.Branch;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition.Effect;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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

    public static List<Milestone> readCampaign(Reader reader) throws IOException {
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var milestones = new ArrayList<Milestone>();
        try {
            json.beginArray();
            while (json.hasNext()) {
                if (milestones.size() >= FrontierSettings.MAX_MILESTONES) {
                    throw new IllegalArgumentException("Expected at most " + FrontierSettings.MAX_MILESTONES + " milestones");
                }
                milestones.add(readCampaignMilestone(json));
            }
            json.endArray();
            if (json.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected one array of milestones");
            }
            return FrontierSettings.validatedMilestones(milestones);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            throw new IOException("Invalid campaign at " + json.getPath() + ". " + e.getMessage(), e);
        }
    }

    private static Milestone readCampaignMilestone(JsonReader json) throws IOException {
        Long xp = null;
        Integer width = null;
        String stage = null;
        String name = null;
        var fields = new HashSet<String>();
        json.beginObject();
        while (json.hasNext()) {
            String field = json.nextName();
            if (!fields.add(field)) {
                throw new IllegalArgumentException("Duplicate campaign field " + field);
            }
            switch (field) {
                case "xp" -> xp = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                case "width" -> width = Integer.parseInt(readValue(json, JsonToken.NUMBER, field));
                case "stage" -> stage = readValue(json, JsonToken.STRING, field);
                case "name" -> name = readValue(json, JsonToken.STRING, field);
                default -> throw new IllegalArgumentException("Unknown campaign field " + field);
            }
        }
        json.endObject();
        if (xp == null || width == null) {
            throw new IllegalArgumentException("Each milestone needs xp and width");
        }
        return new Milestone(xp, width, stage, name);
    }

    private static String readValue(JsonReader json, JsonToken type, String field) throws IOException {
        if (json.peek() != type) {
            throw new IllegalArgumentException("Invalid value for " + field);
        }
        return json.nextString();
    }

    public static UpgradeDefinition readDatapackUpgrade(String id, Reader reader) throws IOException {
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new HashSet<String>();
        String name = null;
        Branch branch = null;
        NexusTier tier = null;
        long price = 0;
        Effect effect = null;
        int value = 0;
        List<String> requires = List.of();
        try {
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate upgrade field " + field);
                }
                switch (field) {
                    case "name" -> name = readValue(json, JsonToken.STRING, field);
                    case "branch" -> branch = Branch.valueOf(readValue(json, JsonToken.STRING, field));
                    case "tier" -> tier = NexusTier.valueOf(readValue(json, JsonToken.STRING, field));
                    case "price" -> price = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                    case "effect" -> effect = Effect.valueOf(readValue(json, JsonToken.STRING, field));
                    case "value" -> value = Integer.parseInt(readValue(json, JsonToken.NUMBER, field));
                    case "requires" -> requires = readUpgradeRequirements(json);
                    default -> throw new IllegalArgumentException("Unknown upgrade field " + field);
                }
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected one upgrade object");
            }
            if (effect == Effect.ADDON_ABILITY) {
                throw new IllegalArgumentException("ADDON_ABILITY requires a Java Developer API registration");
            }
            return new UpgradeDefinition(id, name, branch, tier, price, effect, value, requires);
        } catch (IOException | IllegalArgumentException | IllegalStateException | NullPointerException e) {
            throw new IOException("Invalid upgrade at " + json.getPath() + ". " + e.getMessage(), e);
        }
    }

    private static List<String> readUpgradeRequirements(JsonReader json) throws IOException {
        var requires = new ArrayList<String>();
        json.beginArray();
        while (json.hasNext()) {
            if (requires.size() >= UpgradeDefinition.MAX_REQUIREMENTS) {
                throw new IllegalArgumentException("Too many upgrade prerequisites");
            }
            requires.add(readValue(json, JsonToken.STRING, "requires"));
        }
        json.endArray();
        return requires;
    }

    public static CustomWorldChallenge readDatapackChallenge(String id, Reader reader) throws IOException {
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new HashSet<String>();
        String name = null;
        String description = null;
        CustomWorldChallenge.Trigger trigger = null;
        String entry = null;
        Integer target = null;
        Integer xp = null;
        try {
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate challenge field " + field);
                }
                switch (field) {
                    case "name" -> name = readValue(json, JsonToken.STRING, field);
                    case "description" -> description = readValue(json, JsonToken.STRING, field);
                    case "trigger" -> trigger = CustomWorldChallenge.Trigger.valueOf(readValue(json, JsonToken.STRING, field));
                    case "entry" -> entry = readValue(json, JsonToken.STRING, field);
                    case "target" -> target = Integer.parseInt(readValue(json, JsonToken.NUMBER, field));
                    case "xp" -> xp = Integer.parseInt(readValue(json, JsonToken.NUMBER, field));
                    default -> throw new IllegalArgumentException("Unknown challenge field " + field);
                }
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT || target == null || xp == null) {
                throw new IllegalArgumentException("Expected one challenge object with target and xp");
            }
            return new CustomWorldChallenge(id, name, description, trigger, entry, new WorldChallenge.Rule(target, xp));
        } catch (IOException | IllegalArgumentException | IllegalStateException | NullPointerException e) {
            throw new IOException("Invalid challenge at " + json.getPath() + ". " + e.getMessage(), e);
        }
    }

    public static DimensionRules.Rule readDatapackDimension(Reader reader) throws IOException {
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new HashSet<String>();
        DimensionRules.Mode mode = null;
        Long entryXp = null;
        BigDecimal multiplier = null;
        List<DimensionRules.Step> steps = null;
        List<RewardRule> rewards = List.of();
        try {
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate dimension field " + field);
                }
                switch (field) {
                    case "mode" -> mode = DimensionRules.Mode.valueOf(readValue(json, JsonToken.STRING, field));
                    case "entryXp" -> entryXp = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                    case "multiplier" -> multiplier = new BigDecimal(readValue(json, JsonToken.NUMBER, field));
                    case "steps" -> steps = readDimensionSteps(json);
                    case "rewards" -> rewards = readDimensionRewards(json);
                    default -> throw new IllegalArgumentException("Unknown dimension field " + field);
                }
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT || mode == null || entryXp == null || multiplier == null || steps == null) {
                throw new IllegalArgumentException("Expected one dimension rule with mode, entryXp, multiplier, and steps");
            }
            return new DimensionRules.Rule(mode, entryXp, multiplier, steps, rewards);
        } catch (IOException | IllegalArgumentException | IllegalStateException | JsonParseException | NullPointerException e) {
            throw new IOException("Invalid dimension rule at " + json.getPath() + ". " + e.getMessage(), e);
        }
    }

    private static List<DimensionRules.Step> readDimensionSteps(JsonReader json) throws IOException {
        var steps = new ArrayList<DimensionRules.Step>();
        json.beginArray();
        while (json.hasNext()) {
            if (steps.size() >= 1000) {
                throw new IllegalArgumentException("At most 1000 dimension steps are supported");
            }
            var fields = new HashSet<String>();
            Long xp = null;
            Integer width = null;
            long overworldXp = 0;
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate dimension step field " + field);
                }
                switch (field) {
                    case "xp" -> xp = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                    case "width" -> width = Integer.parseInt(readValue(json, JsonToken.NUMBER, field));
                    case "overworldXp" -> overworldXp = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                    default -> throw new IllegalArgumentException("Unknown dimension step field " + field);
                }
            }
            json.endObject();
            if (xp == null || width == null) {
                throw new IllegalArgumentException("Each dimension step needs xp and width");
            }
            steps.add(new DimensionRules.Step(xp, width, overworldXp));
        }
        json.endArray();
        return steps;
    }

    private static List<RewardRule> readDimensionRewards(JsonReader json) throws IOException {
        var rewards = new ArrayList<RewardRule>();
        json.beginArray();
        while (json.hasNext()) {
            if (rewards.size() >= 10_000) {
                throw new IllegalArgumentException("At most 10000 dimension reward rules are supported");
            }
            RewardRule reward = JSON.fromJson(json, RewardRule.class);
            if (reward == null) {
                throw new IllegalArgumentException("Expected a dimension reward rule");
            }
            rewards.add(reward);
        }
        json.endArray();
        return rewards;
    }

    public static AdvancementReward readDatapackAdvancementReward(String id, Reader reader) throws IOException {
        if (!AdvancementReward.accepts(id)) {
            throw new IOException("Expected an eligible exact advancement ID. Frontier progression goals cannot award FXP.");
        }
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new HashSet<String>();
        Long xp = null;
        AdvancementReward.Scope scope = null;
        try {
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate advancement reward field " + field);
                }
                switch (field) {
                    case "xp" -> xp = Long.parseLong(readValue(json, JsonToken.NUMBER, field));
                    case "scope" -> scope = AdvancementReward.Scope.valueOf(readValue(json, JsonToken.STRING, field));
                    default -> throw new IllegalArgumentException("Unknown advancement reward field " + field);
                }
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT || xp == null || scope == null) {
                throw new IllegalArgumentException("Expected one advancement reward object with xp and scope");
            }
            return new AdvancementReward(xp, scope);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            throw new IOException("Invalid advancement reward at " + json.getPath() + ". " + e.getMessage(), e);
        }
    }

    public static void writeSettings(Path path, FrontierSettings settings) throws IOException {
        write(path, settings);
    }

    public static DifficultyPresets.Definition readDatapackDifficulty(String id, Reader reader) throws IOException {
        if (!DifficultyPresets.validId(id)) {
            throw new IOException("Expected a namespaced difficulty preset ID of at most 128 characters");
        }
        var json = new JsonReader(reader);
        json.setStrictness(Strictness.STRICT);
        var fields = new HashSet<String>();
        String name = null;
        BigDecimal multiplier = null;
        try {
            json.beginObject();
            while (json.hasNext()) {
                String field = json.nextName();
                if (!fields.add(field)) {
                    throw new IllegalArgumentException("Duplicate difficulty preset field " + field);
                }
                switch (field) {
                    case "name" -> name = readValue(json, JsonToken.STRING, field);
                    case "multiplier" -> multiplier = new BigDecimal(readValue(json, JsonToken.NUMBER, field));
                    default -> throw new IllegalArgumentException("Unknown difficulty preset field " + field);
                }
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected one difficulty preset object");
            }
            return new DifficultyPresets.Definition(name, multiplier);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            throw new IOException("Invalid difficulty preset at " + json.getPath() + ". " + e.getMessage(), e);
        }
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
