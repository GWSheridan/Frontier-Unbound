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
            if (netherExpanded(progress) && ownedUpgrades.stream()
                .anyMatch(upgrade -> upgrade.effect() == UpgradeDefinition.Effect.NETHER_MILESTONE_DISCOUNT)) {
                completed.add("nexus/wayfinders_charter");
            }
        }
        if (progress.hasEarnedFurnaceReward()) {
            completed.add("nexus/foundry_output");
        }
        if (progress.hasCompletedFoundryShift()) {
            completed.add("nexus/foundry_shift");
        }
        if (netherExpanded(progress)) {
            completed.add("dimensions/charted_depths");
        }
        if (expanded(progress, DimensionRules.END)) {
            completed.add("dimensions/the_end_unfolds");
        }
        if (bothDimensionsAtMaximum(progress)) {
            completed.add("dimensions/boundless_horizons");
        }
        var mastered = progress.masteredDifficulty();
        if (mastered != null) {
            completed.add("mastery/complete_" + mastered.id());
        }
        if (progress.completed() && settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT) {
            completed.add("mastery/no_turning_back");
            if (settings.difficulty() == Difficulty.LEGENDARY) {
                completed.add("mastery/uncompromising");
            } else if (settings.difficulty() == Difficulty.CUSTOM) {
                completed.add("mastery/a_world_of_your_own");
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

    public static int dimensionGoalCount(WorldProgress progress) {
        return expandedDimensionCount(progress) + (bothDimensionsAtMaximum(progress) ? 1 : 0);
    }

    private static boolean bothDimensionsAtMaximum(WorldProgress progress) {
        return atMaximum(progress, DimensionRules.NETHER) && atMaximum(progress, DimensionRules.END);
    }

    private static boolean atMaximum(WorldProgress progress, String id) {
        var rule = progress.settings().dimensions().rule(id);
        var state = progress.dimension(id);
        return rule != null && state != null && state.step() > 0 && state.step() == rule.steps().size() - 1;
    }

    public static boolean netherExpanded(WorldProgress progress) {
        return expanded(progress, DimensionRules.NETHER);
    }

    private static boolean expanded(WorldProgress progress, String id) {
        var dimension = progress.dimension(id);
        return dimension != null && dimension.step() > 0;
    }
}
