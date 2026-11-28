package io.github.gwsheridan.frontierunbound.progression;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

public record AdvancementReward(long xp, Scope scope) {
    public static final String COMPASS_IN_STONE = "frontierunbound:nexus/compass_in_stone";
    static final Map<String, AdvancementReward> DEFAULTS = Map.of(COMPASS_IN_STONE, new AdvancementReward(20, Scope.PLAYER));
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public AdvancementReward {
        Objects.requireNonNull(scope, "Advancement reward scope is required");
        if (xp < 0 || xp > 1_000_000) {
            throw new IllegalArgumentException("Advancement reward XP must be between 0 and 1000000");
        }
    }

    static Map<String, AdvancementReward> validated(Map<String, AdvancementReward> rewards) {
        if (rewards == null) {
            return DEFAULTS;
        }
        if (rewards.size() > 512) {
            throw new IllegalArgumentException("At most 512 advancement reward rules are supported");
        }
        for (String id : rewards.keySet()) {
            if (id.length() > 256 || !ID.matcher(id).matches()) {
                throw new IllegalArgumentException("Expected an exact advancement ID: " + id);
            }
            if (id.startsWith("frontierunbound:") && !COMPASS_IN_STONE.equals(id)) {
                throw new IllegalArgumentException("Frontier progression goals cannot award FXP: " + id);
            }
        }
        return Map.copyOf(rewards);
    }

    public enum Scope { PLAYER, WORLD }
}
