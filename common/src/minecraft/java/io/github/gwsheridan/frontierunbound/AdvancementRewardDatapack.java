package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.AdvancementReward;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.packs.resources.ResourceManager;

record AdvancementRewardDatapack(Map<String, AdvancementReward> rewards, String error) {
    static final AdvancementRewardDatapack EMPTY = new AdvancementRewardDatapack(Map.of(), null);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/advancement_rewards");

    static AdvancementRewardDatapack load(ResourceManager manager) {
        var files = FILES.listMatchingResources(manager);
        if (files.isEmpty()) {
            return EMPTY;
        }
        if (files.size() > AdvancementReward.MAX_RULES) {
            return new AdvancementRewardDatapack(Map.of(), "At most " + AdvancementReward.MAX_RULES + " advancement rewards are supported");
        }
        var rewards = new HashMap<String, AdvancementReward>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            String id = FILES.fileToId(file).toString();
            try (var reader = resource.openAsReader()) {
                rewards.put(id, ProgressFiles.readDatapackAdvancementReward(id, reader));
            } catch (IOException e) {
                return new AdvancementRewardDatapack(Map.of(), id + " (" + resource.sourcePackId() + "): " + e.getMessage());
            }
        }
        return new AdvancementRewardDatapack(Map.copyOf(rewards), null);
    }

    FrontierSettings apply(FrontierSettings settings, ServerAdvancementManager advancements) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        if (rewards.isEmpty()) {
            return settings;
        }
        for (String id : rewards.keySet().stream().sorted().toList()) {
            var advancement = advancements.get(Identifier.parse(id));
            if (advancement == null || advancement.value().display().isEmpty()) {
                throw new IOException("Datapack advancement reward needs a loaded advancement with display: " + id);
            }
        }
        var merged = new HashMap<>(settings.advancementRewards());
        merged.putAll(rewards);
        try {
            return settings.withAdvancementRewards(merged);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid combined advancement rewards. " + e.getMessage(), e);
        }
    }
}
