package io.github.gwsheridan.frontierunbound.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public enum WorldChallenge {
    ORES("miners_fortune", 24, 60),
    CROPS("bountiful_harvest", 32, 45),
    BREEDING("growing_herd", 8, 50),
    HOSTILES("frontier_defender", 12, 70),
    BIOMES("overworld_scout", 4, 100);

    public static final List<WorldChallenge> CATALOG = List.of(values());
    private final String id;
    private final Rule defaults;

    WorldChallenge(String id, int target, int xp) {
        this.id = id;
        defaults = new Rule(target, xp);
    }

    public String id() {
        return id;
    }

    public Rule rule(FrontierSettings settings) {
        return settings.worldChallenges().get(id);
    }

    static Map<String, Rule> validated(Map<String, Rule> overrides) {
        var rules = new LinkedHashMap<String, Rule>();
        for (var challenge : CATALOG) {
            rules.put(challenge.id, challenge.defaults);
        }
        if (overrides != null) {
            if (!rules.keySet().containsAll(overrides.keySet())) {
                throw new IllegalArgumentException("Unknown Frontier world challenge ID");
            }
            rules.putAll(overrides);
        }
        return Map.copyOf(rules);
    }

    public record Rule(int target, int xp) {
        public Rule {
            if (target < 0 || target > 1_000_000 || xp < 0 || xp > 1_000_000) {
                throw new IllegalArgumentException("Invalid Frontier world challenge target or reward");
            }
        }
    }

    public record Status(WorldChallenge challenge, int count, Rule rule) {
        public Status {
            if (rule.target() == 0 || count < 0 || count > rule.target()) {
                throw new IllegalArgumentException("Invalid Frontier world challenge status");
            }
        }

        public boolean complete() {
            return count == rule.target();
        }
    }
}
