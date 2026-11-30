package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

record DimensionDatapack(Map<String, DimensionRules.Rule> rules, String error) {
    static final DimensionDatapack EMPTY = new DimensionDatapack(Map.of(), null);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/dimensions");

    static DimensionDatapack load(ResourceManager manager) {
        var files = FILES.listMatchingResources(manager);
        if (files.isEmpty()) {
            return EMPTY;
        }
        if (files.size() > DimensionRules.MAX_DIMENSIONS) {
            return new DimensionDatapack(Map.of(), "At most " + DimensionRules.MAX_DIMENSIONS + " dimension rules are supported");
        }
        var rules = new HashMap<String, DimensionRules.Rule>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            String id = FILES.fileToId(file).toString();
            try (var reader = resource.openAsReader()) {
                var rule = ProgressFiles.readDatapackDimension(reader);
                new DimensionRules(false, Map.of(id, rule));
                rules.put(id, rule);
            } catch (IOException | IllegalArgumentException e) {
                return new DimensionDatapack(Map.of(), id + " (" + resource.sourcePackId() + "): " + e.getMessage());
            }
        }
        return new DimensionDatapack(Map.copyOf(rules), null);
    }

    FrontierSettings apply(FrontierSettings settings, Predicate<Identifier> dimensionExists) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        if (rules.isEmpty()) {
            return settings;
        }
        for (String id : rules.keySet().stream().sorted().toList()) {
            if (!dimensionExists.test(Identifier.parse(id))) {
                throw new IOException("Datapack dimension rule targets unknown dimension " + id);
            }
        }
        try {
            return settings.withDimensions(settings.dimensions().withOverrides(rules));
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid datapack dimension settings. " + e.getMessage());
        }
    }
}
