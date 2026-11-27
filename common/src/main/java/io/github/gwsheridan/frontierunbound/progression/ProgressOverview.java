package io.github.gwsheridan.frontierunbound.progression;

public record ProgressOverview(String stage, Difficulty difficulty, int width, int originX, int originZ,
                               long earned, long spendable, int nextWidth, long expansionXp,
                               String nextStage, long stageXp) {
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
        return new ProgressOverview(progress.stage().name(), settings.difficulty(), width, origin.x(), origin.z(),
            progress.earnedXp(), progress.spendableXp(), nextWidth, expansionXp, nextStage, stageXp);
    }

    public double expansionProgress() {
        return nextWidth == 0 ? 1.0 : Math.clamp((double) earned / expansionXp, 0.0, 1.0);
    }
}
