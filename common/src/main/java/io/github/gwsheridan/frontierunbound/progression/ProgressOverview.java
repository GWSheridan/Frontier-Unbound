package io.github.gwsheridan.frontierunbound.progression;

public record ProgressOverview(String stage, Difficulty difficulty, int width, int originX, int originZ,
                               long earned, long spendable, int nextWidth, long expansionXp,
                               String nextStage, long stageXp, int depth, TerritoryBounds bounds,
                               int allocatedWidth, boolean expansionReady, ChunkMap chunkMap, String difficultyPresetName) {
    public static ProgressOverview from(WorldProgress progress) {
        var settings = progress.settings();
        int width = progress.width();
        int nextWidth = 0;
        long expansionXp = 0;
        String nextStage = "";
        long stageXp = 0;
        var milestones = settings.milestones();
        for (int i = progress.milestone() + 1; i < milestones.size(); i++) {
            var milestone = milestones.get(i);
            if (nextWidth == 0 && settings.width(milestone) > width) {
                nextWidth = settings.width(milestone);
                expansionXp = settings.requirement(milestone);
            }
            if (nextStage.isEmpty() && milestone.stage() != null) {
                nextStage = milestone.name();
                stageXp = settings.requirement(milestone);
            }
            if (nextWidth != 0 && !nextStage.isEmpty()) {
                break;
            }
        }
        var origin = progress.origin();
        int directionalNext = progress.nextDirectionalMilestone();
        boolean ready = progress.directionalExpansionReady();
        if (progress.bounds() != null) {
            nextWidth = directionalNext < 0 ? 0 : settings.width(milestones.get(directionalNext));
            expansionXp = directionalNext < 0 ? 0 : settings.requirement(milestones.get(directionalNext));
        }
        var preset = settings.difficultyPresets().selectedDefinition();
        return new ProgressOverview(progress.stage().name(), settings.difficulty(), width, origin.x(), origin.z(),
            progress.earnedXp(), progress.spendableXp(), nextWidth, expansionXp, nextStage, stageXp,
            progress.depth(), progress.bounds(), progress.allocatedWidth(), ready, progress.chunkMap(), preset == null ? null : preset.name());
    }

    public double expansionProgress() {
        if (chunkMap != null) {
            return chunkMap.full() ? 1.0 : Math.clamp((double) spendable / chunkMap.cost(), 0.0, 1.0);
        }
        return nextWidth == 0 || expansionReady ? 1.0 : Math.clamp((double) earned / expansionXp, 0.0, 1.0);
    }
}
