package io.github.gwsheridan.frontierunbound.progression;

public record GuardianBalance(int health, int attack) {
    public static final int FIRST_VICTORY_XP = 750;

    public static GuardianBalance plan(FrontierSettings settings, int milestone, int defenders) {
        int tier = settings.difficulty().encounterTier(settings.progressionMultiplier());
        int stageHealth = 4 * Math.clamp(milestone / 4, 0, 8);
        int groupHealth = 24 * (Math.clamp(defenders, 1, 8) - 1);
        return new GuardianBalance(96 + 12 * tier + stageHealth + groupHealth, 7 + tier);
    }
}
