package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.server.packs.resources.ResourceManager;

record DifficultyDatapack(Map<String, DifficultyPresets.Definition> definitions, String error) {
    static final DifficultyDatapack EMPTY = new DifficultyDatapack(Map.of(), null);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/difficulty_presets");

    static DifficultyDatapack load(ResourceManager manager) {
        var files = FILES.listMatchingResources(manager);
        if (files.isEmpty()) {
            return EMPTY;
        }
        if (files.size() > DifficultyPresets.MAX_PRESETS) {
            return new DifficultyDatapack(Map.of(), "At most " + DifficultyPresets.MAX_PRESETS + " named difficulty presets are supported");
        }
        var definitions = new HashMap<String, DifficultyPresets.Definition>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            String id = FILES.fileToId(file).toString();
            try (var reader = resource.openAsReader()) {
                definitions.put(id, ProgressFiles.readDatapackDifficulty(id, reader));
            } catch (IOException e) {
                return new DifficultyDatapack(Map.of(), id + " (" + resource.sourcePackId() + "): " + e.getMessage());
            }
        }
        return new DifficultyDatapack(Map.copyOf(definitions), null);
    }

    FrontierSettings apply(FrontierSettings settings) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        try {
            var presets = settings.difficultyPresets().withDefinitions(definitions);
            presets.selectedDefinition();
            return definitions.isEmpty() ? settings : settings.withDifficultyPresets(presets);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage(), e);
        }
    }
}
