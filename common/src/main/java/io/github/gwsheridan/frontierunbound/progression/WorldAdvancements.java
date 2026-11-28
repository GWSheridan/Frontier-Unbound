package io.github.gwsheridan.frontierunbound.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class WorldAdvancements {
    private WorldAdvancements() {}

    public static List<String> completed(WorldProgress progress) {
        var completed = new ArrayList<String>();
        var settings = progress.settings();
        var chunks = progress.chunkMap();
        boolean expanded = chunks == null ? progress.allocatedWidth() > settings.startingWidth() : chunks.size() > 0;
        if (expanded) {
            completed.add("territory/wider_horizon");
            if (progress.bounds() != null) {
                completed.add("territory/take_a_bearing");
            }
            if (chunks != null && chunks.size() > 1) {
                completed.add("territory/plot_by_plot");
            }
        }

        var ownedUpgrades = settings.upgrades().stream().filter(upgrade -> progress.ownsUpgrade(upgrade.id())).toList();
        if (!ownedUpgrades.isEmpty()) {
            completed.add("nexus/foundations_of_power");
            var ownedBranches = countByBranch(ownedUpgrades);
            if (ownedBranches.size() >= 3) {
                completed.add("nexus/a_place_for_every_tool");
            }
            if (ownedUpgrades.stream().anyMatch(upgrade -> !upgrade.requires().isEmpty())) {
                completed.add("nexus/branch_builder");
            }
            if (ownedUpgrades.stream().anyMatch(upgrade -> upgrade.tier() == NexusTier.ANCIENT)) {
                completed.add("nexus/ancient_investment");
            }
            var configuredBranches = countByBranch(settings.upgrades());
            if (ownedBranches.entrySet().stream().anyMatch(branch -> branch.getValue() >= 2
                && branch.getValue().equals(configuredBranches.get(branch.getKey())))) {
                completed.add("nexus/the_whole_branch");
            }
            if (ownedUpgrades.stream().map(UpgradeDefinition::tier).distinct().count() == NexusTier.values().length) {
                completed.add("nexus/upgrade_ladder");
            }
        }
        if (netherExpanded(progress)) {
            completed.add("dimensions/charted_depths");
        }
        if (expanded(progress, DimensionRules.END)) {
            completed.add("dimensions/the_end_unfolds");
        }
        var mastered = progress.masteredDifficulty();
        if (mastered != null) {
            completed.add("mastery/complete_" + mastered.id());
        }
        if (progress.completed() && settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT) {
            completed.add("mastery/no_turning_back");
            if (settings.difficulty() == Difficulty.LEGENDARY) {
                completed.add("mastery/uncompromising");
            }
        }
        return completed;
    }

    private static Map<UpgradeDefinition.Branch, Long> countByBranch(List<UpgradeDefinition> upgrades) {
        return upgrades.stream().collect(Collectors.groupingBy(UpgradeDefinition::branch, Collectors.counting()));
    }

    public static int expandedDimensionCount(WorldProgress progress) {
        return (netherExpanded(progress) ? 1 : 0) + (expanded(progress, DimensionRules.END) ? 1 : 0);
    }

    public static boolean netherExpanded(WorldProgress progress) {
        return expanded(progress, DimensionRules.NETHER);
    }

    private static boolean expanded(WorldProgress progress, String id) {
        var dimension = progress.dimension(id);
        return dimension != null && dimension.step() > 0;
    }
}
