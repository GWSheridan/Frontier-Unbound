package io.github.gwsheridan.frontierunbound.progression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public record UpgradeDefinition(String id, String name, Branch branch, NexusTier tier, long price,
                                Effect effect, int value, List<String> requires) {
    public static final int MAX_UPGRADES = 128;
    public static final int MAX_REQUIREMENTS = 8;
    public static final int MAX_ID = 80;
    public static final int MAX_NAME = 48;
    private static final Pattern BUILTIN_ID = Pattern.compile("[a-z0-9_]{1,40}");
    private static final Pattern ADDON_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public UpgradeDefinition {
        Objects.requireNonNull(id, "Upgrade ID is required");
        Objects.requireNonNull(name, "Upgrade name is required");
        Objects.requireNonNull(branch, "Upgrade branch is required");
        Objects.requireNonNull(tier, "Upgrade tier is required");
        Objects.requireNonNull(effect, "Upgrade effect is required");
        requires = requires == null ? List.of() : List.copyOf(requires);
        if (!(namespaced(id) || (effect != Effect.ADDON_ABILITY && BUILTIN_ID.matcher(id).matches()))
            || name.isBlank() || name.length() > MAX_NAME
            || name.codePoints().anyMatch(Character::isISOControl) || price <= 0 || value <= 0
            || value > effect.maximum || requires.size() > MAX_REQUIREMENTS
            || new HashSet<>(requires).size() != requires.size()
            || requires.stream().anyMatch(key -> !BUILTIN_ID.matcher(key).matches() && !namespaced(key))) {
            throw new IllegalArgumentException("Invalid world upgrade " + id);
        }
    }

    private static boolean namespaced(String id) {
        return id.length() <= MAX_ID && ADDON_ID.matcher(id).matches();
    }

    static List<UpgradeDefinition> defaults(SurveyUpgrade survey) {
        var definitions = new ArrayList<>(enchantedDefaults(survey));
        definitions.add(new UpgradeDefinition("prospectors_luck", "Prospector's Luck", Branch.FORTUNE, NexusTier.ANCIENT,
            100, Effect.FORTUNE_CHANCE, 15, List.of()));
        definitions.add(new UpgradeDefinition("foundry_charter", "Foundry Charter", Branch.AUTOMATION, NexusTier.ANCIENT,
            110, Effect.FURNACE_REWARD, 2, List.of()));
        return List.copyOf(definitions);
    }

    static List<UpgradeDefinition> enchantedDefaults(SurveyUpgrade survey) {
        var definitions = new ArrayList<>(advancedDefaults(survey));
        definitions.add(new UpgradeDefinition("frontier_ward", "Frontier Ward", Branch.PROTECTION, NexusTier.ENCHANTED,
            80, Effect.HOSTILE_DAMAGE_REDUCTION, 20, List.of()));
        definitions.add(new UpgradeDefinition("nether_wayfinding", "Nether Wayfinding", Branch.DIMENSIONS, NexusTier.ENCHANTED,
            90, Effect.NETHER_MILESTONE_DISCOUNT, 20, List.of()));
        return List.copyOf(definitions);
    }

    static List<UpgradeDefinition> advancedDefaults(SurveyUpgrade survey) {
        var definitions = new ArrayList<>(reinforcedDefaults(survey));
        definitions.add(new UpgradeDefinition("vanguard_discipline", "Vanguard Discipline", Branch.COMBAT, NexusTier.ADVANCED,
            65, Effect.COMBAT_BONUS, 2, List.of()));
        definitions.add(new UpgradeDefinition("cartographers_log", "Cartographer's Log", Branch.EXPLORATION, NexusTier.ADVANCED,
            55, Effect.BIOME_BONUS, 15, List.of()));
        return List.copyOf(definitions);
    }

    static List<UpgradeDefinition> reinforcedDefaults(SurveyUpgrade survey) {
        return List.of(legacySurvey(survey),
            new UpgradeDefinition("chartered_routes", "Chartered Routes", Branch.EXPANSION, NexusTier.REINFORCED,
                35, Effect.CHUNK_DISCOUNT, 35, List.of(SurveyUpgrade.ID)),
            new UpgradeDefinition("prospectors_ledger", "Prospector's Ledger", Branch.MINING, NexusTier.BASIC,
                20, Effect.MINING_BONUS, 1, List.of()),
            new UpgradeDefinition("deep_survey", "Deep Survey", Branch.MINING, NexusTier.REINFORCED,
                45, Effect.MINING_BONUS, 2, List.of("prospectors_ledger")),
            new UpgradeDefinition("harvest_records", "Harvest Records", Branch.AGRICULTURE, NexusTier.BASIC,
                20, Effect.HARVEST_BONUS, 1, List.of()),
            new UpgradeDefinition("granary_network", "Granary Network", Branch.AGRICULTURE, NexusTier.REINFORCED,
                45, Effect.HARVEST_BONUS, 2, List.of("harvest_records")));
    }

    static UpgradeDefinition legacySurvey(SurveyUpgrade survey) {
        return new UpgradeDefinition(SurveyUpgrade.ID, "Survey Lines", Branch.EXPANSION, NexusTier.BASIC,
            survey.price(), Effect.CHUNK_DISCOUNT, survey.discountPercent(), List.of());
    }

    static List<UpgradeDefinition> validated(List<UpgradeDefinition> definitions) {
        if (definitions.size() > MAX_UPGRADES) {
            throw new IllegalArgumentException("At most " + MAX_UPGRADES + " world upgrades are supported.");
        }
        var catalog = new HashMap<String, UpgradeDefinition>();
        for (var definition : definitions) {
            if (catalog.putIfAbsent(definition.id(), definition) != null) {
                throw new IllegalArgumentException("Duplicate world upgrade " + definition.id());
            }
        }
        var checked = new HashSet<String>();
        var visiting = new HashSet<String>();
        for (var definition : definitions) {
            validateRequirements(definition.id(), catalog, checked, visiting);
        }
        return List.copyOf(definitions);
    }

    private static void validateRequirements(String id, Map<String, UpgradeDefinition> catalog, Set<String> checked,
                                             Set<String> visiting) {
        if (checked.contains(id)) {
            return;
        }
        var definition = catalog.get(id);
        if (definition == null) {
            throw new IllegalArgumentException("Unknown required world upgrade " + id);
        }
        if (!visiting.add(id)) {
            throw new IllegalArgumentException("Circular world upgrade requirements at " + id);
        }
        for (String required : definition.requires()) {
            validateRequirements(required, catalog, checked, visiting);
        }
        visiting.remove(id);
        checked.add(id);
    }

    public static long discountedCost(long cost, int percent) {
        long savings = (cost / 100) * percent + (cost % 100) * percent / 100;
        return cost - savings;
    }

    public enum Branch { EXPANSION, MINING, AGRICULTURE, COMBAT, EXPLORATION, PROTECTION, DIMENSIONS, FORTUNE, AUTOMATION, MASTERY }

    public enum Effect {
        CHUNK_DISCOUNT(90), MINING_BONUS(100), HARVEST_BONUS(100), COMBAT_BONUS(100), BIOME_BONUS(100),
        HOSTILE_DAMAGE_REDUCTION(90), NETHER_MILESTONE_DISCOUNT(90), FORTUNE_CHANCE(100), FURNACE_REWARD(100),
        ADDON_ABILITY(1);

        private final int maximum;

        Effect(int maximum) {
            this.maximum = maximum;
        }
    }

    public enum Status {
        AVAILABLE, OWNED, PREREQUISITE, WRONG_MODE, STARTING_CHUNK, TERRITORY_FULL, NO_EFFECT, NETHER_INACTIVE,
        NETHER_NO_EFFECT, FURNACE_INACTIVE, ADDON_UNAVAILABLE
    }
}
