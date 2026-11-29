package io.github.gwsheridan.frontierunbound.progression;

public record SiegeRules(boolean allowBaseDamage, Integer victoryXp, Integer cooldownSeconds, Integer timeLimitSeconds) {
    public static final SiegeRules DEFAULT = new SiegeRules(false, 150, 180, 300);

    public SiegeRules {
        victoryXp = value(victoryXp, 150, 0, 1_000_000, "victoryXp");
        cooldownSeconds = value(cooldownSeconds, 180, 0, 86_400, "cooldownSeconds");
        timeLimitSeconds = value(timeLimitSeconds, 300, 30, 3600, "timeLimitSeconds");
    }

    private static int value(Integer configured, int fallback, int minimum, int maximum, String name) {
        if (configured == null) {
            return fallback;
        }
        if (configured < minimum || configured > maximum) {
            throw new IllegalArgumentException("Siege " + name + " must be between " + minimum + " and " + maximum);
        }
        return configured;
    }

    public static Plan plan(FrontierSettings settings, int milestone, int players) {
        long difficulty = settings.difficulty().requirement(1000, settings.customMultiplier());
        int tier = difficulty <= 500 ? 0 : difficulty <= 1000 ? 1 : difficulty <= 2000 ? 2
            : difficulty <= 4000 ? 3 : difficulty <= 8000 ? 4 : 5;
        int worldGrowth = Math.min(2, milestone / 8);
        int groupGrowth = 2 * (Math.clamp(players, 1, 12) - 1);
        return new Plan(tier >= 3 ? 4 : 3, 3 + tier + worldGrowth + groupGrowth, tier);
    }

    public record Plan(int waves, int openingMobs, int tier) {
        public int mobs(int wave) {
            return Math.min(24, openingMobs + wave - 1);
        }
    }
}
