package io.github.gwsheridan.frontierunbound.progression;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record DimensionRules(boolean enabled, Map<String, Rule> rules) {
    public static final String OVERWORLD = "minecraft:overworld";
    public static final String NETHER = "minecraft:the_nether";
    public static final String END = "minecraft:the_end";
    public static final int END_ARENA_WIDTH = 256;
    public static final int MAX_DIMENSIONS = 1024;
    public static final int MAX_STEPS = 1000;

    private static final Map<String, Rule> DEFAULTS = Map.of(
        NETHER, new Rule(Mode.INDEPENDENT, 120, BigDecimal.ONE,
            List.of(new Step(0, 64, 0), new Step(500, 96, 0), new Step(1500, 128, 0),
                new Step(3600, 256, 0), new Step(12000, 512, 0), new Step(30000, 1024, 0)),
            List.of(new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "minecraft:nether_quartz_ore", null, 6),
                new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "minecraft:ancient_debris", null, 60))),
        END, new Rule(Mode.INDEPENDENT, 8800, BigDecimal.ONE,
            List.of(new Step(0, END_ARENA_WIDTH, 0), new Step(5000, 512, 0), new Step(9000, 1024, 0),
                new Step(15000, 2560, 0), new Step(30000, 8192, 0)),
            List.of(new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "minecraft:end_stone", null, 1),
                new FrontierSettings.RewardRule(FrontierSettings.Activity.KILL, "minecraft:shulker", null, 40))));
    public static final DimensionRules DISABLED = new DimensionRules(false, DEFAULTS);

    public DimensionRules {
        rules = rules == null ? DEFAULTS : Map.copyOf(rules);
        if (rules.size() > MAX_DIMENSIONS || rules.containsKey(OVERWORLD)
            || rules.keySet().stream().anyMatch(id -> !id.equals("*") && (id.length() > 256 || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")))) {
            throw new IllegalArgumentException("Invalid dimension rule IDs. Configure the Overworld in the main preset.");
        }
        Rule end = rules.get(END);
        if (end != null && end.steps().getFirst().width() < END_ARENA_WIDTH) {
            throw new IllegalArgumentException("The End needs a starting width of at least 256 blocks for the dragon arena.");
        }
        Rule nether = rules.get(NETHER);
        if (nether != null && nether.steps().getFirst().width() < 16) {
            throw new IllegalArgumentException("The Nether needs a starting width of at least 16 blocks for portal landings.");
        }
    }

    public DimensionRules withEnabled(boolean value) {
        return new DimensionRules(value, rules);
    }

    public DimensionRules withOverrides(Map<String, Rule> overrides) {
        if (overrides.isEmpty()) {
            return this;
        }
        var merged = new HashMap<>(rules);
        merged.putAll(overrides);
        return new DimensionRules(enabled, merged);
    }

    public Rule rule(String id) {
        if (!enabled || OVERWORLD.equals(id)) {
            return null;
        }
        Rule explicit = rules.get(id);
        return explicit != null || NETHER.equals(id) || END.equals(id) ? explicit : rules.get("*");
    }

    public enum Mode {
        INDEPENDENT, SHARED, LINKED
    }

    public record Rule(Mode mode, long entryXp, BigDecimal multiplier, List<Step> steps,
                       List<FrontierSettings.RewardRule> rewards) {
        public Rule {
            Objects.requireNonNull(mode, "Dimension progression mode");
            if (entryXp < 0 || !FrontierSettings.isValidCustomMultiplier(multiplier)) {
                throw new IllegalArgumentException("Invalid dimension entry FXP or difficulty multiplier.");
            }
            steps = List.copyOf(steps);
            rewards = rewards == null ? List.of() : List.copyOf(rewards);
            if (steps.isEmpty() || steps.size() > MAX_STEPS || rewards.size() > 10000
                || steps.getFirst().xp() != 0 || steps.getFirst().overworldXp() != 0) {
                throw new IllegalArgumentException("Dimension steps must begin at zero FXP.");
            }
            long previousXp = -1;
            long previousOverworld = 0;
            int previousWidth = 0;
            for (Step step : steps) {
                if (step.xp() <= previousXp || step.overworldXp() < previousOverworld
                    || step.width() <= previousWidth || (mode != Mode.LINKED && step.overworldXp() != 0)) {
                    throw new IllegalArgumentException("Dimension XP and widths must increase. Linked Overworld thresholds cannot decrease.");
                }
                previousXp = step.xp();
                previousOverworld = step.overworldXp();
                previousWidth = step.width();
            }
        }

        public long requirement(Step step, FrontierSettings settings, int discount) {
            long base = settings.difficulty().requirement(step.xp(), settings.progressionMultiplier(), multiplier);
            return UpgradeDefinition.discountedCost(base, discount);
        }

        public int advance(int current, long localXp, long worldXp, FrontierSettings settings, int discount) {
            long xp = mode == Mode.SHARED ? worldXp : localXp;
            while (current + 1 < steps.size()) {
                Step next = steps.get(current + 1);
                if (xp < requirement(next, settings, discount) || worldXp < next.overworldXp()) {
                    break;
                }
                current++;
            }
            return current;
        }
    }

    public record Step(long xp, int width, long overworldXp) {
        public Step {
            if (xp < 0 || width < 1 || width > FrontierSettings.VANILLA_WIDTH || overworldXp < 0) {
                throw new IllegalArgumentException("Invalid dimension expansion step.");
            }
        }
    }
}
