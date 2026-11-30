package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

record ChallengeDatapack(List<CustomWorldChallenge> definitions, String error) {
    static final ChallengeDatapack EMPTY = new ChallengeDatapack(List.of(), null);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/world_challenges");

    static ChallengeDatapack load(ResourceManager manager) {
        var files = FILES.listMatchingResources(manager);
        if (files.isEmpty()) {
            return EMPTY;
        }
        if (files.size() > CustomWorldChallenge.MAX_CHALLENGES) {
            return new ChallengeDatapack(List.of(),
                "At most " + CustomWorldChallenge.MAX_CHALLENGES + " custom world challenges are supported");
        }
        var definitions = new ArrayList<CustomWorldChallenge>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            var id = FILES.fileToId(file);
            try (var reader = resource.openAsReader()) {
                var definition = ProgressFiles.readDatapackChallenge(id.toString(), reader);
                validateEntry(definition);
                definitions.add(definition);
            } catch (IOException e) {
                return new ChallengeDatapack(List.of(), id + " (" + resource.sourcePackId() + "): " + e.getMessage());
            }
        }
        return new ChallengeDatapack(List.copyOf(definitions), null);
    }

    FrontierSettings apply(FrontierSettings settings) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        FrontierSettings merged;
        try {
            merged = settings.withAdditionalChallenges(definitions);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid custom world challenge catalogue. " + e.getMessage());
        }
        for (var definition : merged.customChallenges()) {
            validateEntry(definition);
        }
        return merged;
    }

    private static void validateEntry(CustomWorldChallenge definition) throws IOException {
        var entry = Identifier.parse(definition.entry());
        boolean registered = switch (definition.trigger()) {
            case MINE_BLOCK -> BuiltInRegistries.BLOCK.containsKey(entry);
            case KILL_ENTITY -> BuiltInRegistries.ENTITY_TYPE.containsKey(entry);
        };
        if (!registered) {
            throw new IOException("Challenge " + definition.id() + " targets unknown entry " + entry);
        }
    }
}
