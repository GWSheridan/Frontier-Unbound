package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.server.packs.resources.ResourceManager;

record UpgradeDatapack(List<UpgradeDefinition> definitions, String error) {
    static final UpgradeDatapack EMPTY = new UpgradeDatapack(List.of(), null);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/upgrades");

    static UpgradeDatapack load(ResourceManager manager) {
        var files = FILES.listMatchingResources(manager);
        if (files.isEmpty()) {
            return EMPTY;
        }
        if (files.size() > UpgradeDefinition.MAX_UPGRADES) {
            return new UpgradeDatapack(List.of(), "At most " + UpgradeDefinition.MAX_UPGRADES + " world upgrades are supported.");
        }
        var definitions = new ArrayList<UpgradeDefinition>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            var id = FILES.fileToId(file);
            try (var reader = resource.openAsReader()) {
                if (FrontierExtensions.hasRegisteredUpgrade(id)) {
                    throw new IOException("The Java Developer API already registered this upgrade ID");
                }
                definitions.add(ProgressFiles.readDatapackUpgrade(id.toString(), reader));
            } catch (IOException e) {
                return new UpgradeDatapack(List.of(), id + " (" + resource.sourcePackId() + "): " + e.getMessage());
            }
        }
        return new UpgradeDatapack(List.copyOf(definitions), null);
    }

    FrontierSettings apply(FrontierSettings settings) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        try {
            return settings.withAdditionalUpgrades(definitions);
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid datapack upgrade catalogue. " + e.getMessage());
        }
    }
}
