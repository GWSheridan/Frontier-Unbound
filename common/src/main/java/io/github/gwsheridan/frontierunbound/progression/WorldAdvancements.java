package io.github.gwsheridan.frontierunbound.progression;

import java.util.ArrayList;
import java.util.List;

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

        long purchasedBranches = settings.upgrades().stream()
            .filter(upgrade -> progress.ownsUpgrade(upgrade.id()))
            .map(UpgradeDefinition::branch).distinct().count();
        if (purchasedBranches > 0) {
            completed.add("nexus/foundations_of_power");
            if (purchasedBranches >= 3) {
                completed.add("nexus/a_place_for_every_tool");
            }
        }
        if (netherExpanded(progress)) {
            completed.add("dimensions/charted_depths");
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

    public static boolean netherExpanded(WorldProgress progress) {
        var nether = progress.dimension(DimensionRules.NETHER);
        return nether != null && nether.step() > 0;
    }
}
