package io.github.gwsheridan.frontierunbound.progression;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public record FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier,
                               LockMode difficultyLock, int startingWidth, int maximumWidth,
                               int animationTicks, boolean starterKit, List<Milestone> milestones,
                               List<RewardRule> rewards, ExpansionMode expansionMode, ChunkRules chunkRules,
                               DimensionRules dimensions, SurveyUpgrade surveyUpgrade, List<UpgradeDefinition> upgrades,
                               FurnaceRewards furnaceRewards, Map<String, AdvancementReward> advancementRewards,
                               Map<String, WorldChallenge.Rule> worldChallenges, SiegeRules siege, PrestigeRules prestige,
                               List<CustomWorldChallenge> customChallenges, DifficultyPresets difficultyPresets) {
    public static final int VERSION = 1;
    public static final int VANILLA_WIDTH = 59_999_968;
    public static final int MAX_ANIMATION_TICKS = 1200;
    public static final int MAX_MILESTONES = 1000;
    public static final int MAX_REWARD_RULES = 10_000;
    private static final Pattern RESOURCE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern STAGE_ID = Pattern.compile("[a-z0-9_]+");
    private static final BigDecimal MIN_CUSTOM_MULTIPLIER = new BigDecimal("0.001");
    private static final BigDecimal MAX_CUSTOM_MULTIPLIER = new BigDecimal("10000");

    public FrontierSettings {
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported settings version " + version);
        }
        Objects.requireNonNull(difficulty, "difficulty");
        Objects.requireNonNull(difficultyLock, "difficultyLock");
        difficultyPresets = difficultyPresets == null ? DifficultyPresets.EMPTY : difficultyPresets;
        if (difficultyPresets.selected() != null) {
            difficulty = Difficulty.CUSTOM;
        }
        expansionMode = expansionMode == null ? ExpansionMode.CLASSIC : expansionMode;
        chunkRules = chunkRules == null ? ChunkRules.DEFAULT : chunkRules;
        dimensions = dimensions == null ? DimensionRules.DISABLED : dimensions;
        surveyUpgrade = surveyUpgrade == null ? SurveyUpgrade.DEFAULT : surveyUpgrade;
        furnaceRewards = furnaceRewards == null ? FurnaceRewards.DEFAULT : furnaceRewards;
        advancementRewards = AdvancementReward.validated(advancementRewards);
        worldChallenges = WorldChallenge.validated(worldChallenges);
        customChallenges = CustomWorldChallenge.validated(customChallenges);
        siege = siege == null ? SiegeRules.DEFAULT : siege;
        prestige = prestige == null ? PrestigeRules.DEFAULT : prestige;
        upgrades = UpgradeDefinition.validated(upgrades == null ? UpgradeDefinition.defaults(surveyUpgrade) : upgrades);
        if (!isValidCustomMultiplier(customMultiplier)) {
            throw new IllegalArgumentException("Custom multiplier must be between 0.001 and 10000 with at most six decimals");
        }
        if (startingWidth < 1 || maximumWidth < startingWidth || maximumWidth > VANILLA_WIDTH
            || animationTicks < 0 || animationTicks > MAX_ANIMATION_TICKS) {
            throw new IllegalArgumentException("Invalid border widths or animation duration");
        }
        milestones = validatedMilestones(milestones);
        rewards = List.copyOf(Objects.requireNonNull(rewards, "rewards"));
        if (rewards.size() > MAX_REWARD_RULES) {
            throw new IllegalArgumentException("Expected at most " + MAX_REWARD_RULES + " reward rules");
        }
    }

    static List<Milestone> validatedMilestones(List<Milestone> milestones) {
        milestones = List.copyOf(Objects.requireNonNull(milestones, "milestones"));
        if (milestones.size() < 2 || milestones.size() > MAX_MILESTONES) {
            throw new IllegalArgumentException("Expected 2–" + MAX_MILESTONES + " milestones");
        }
        Milestone origin = milestones.getFirst();
        if (origin.xp != 0 || origin.width != 1 || origin.stage == null || milestones.getLast().stage == null) {
            throw new IllegalArgumentException("The first milestone must be a stage at 0 FXP and width 1, and the last must be a stage");
        }
        var stages = new HashSet<String>();
        long xp = -1;
        int width = 0;
        for (Milestone milestone : milestones) {
            if (milestone.xp <= xp || milestone.width <= width
                || (milestone.stage != null && !stages.add(milestone.stage))) {
                throw new IllegalArgumentException("Milestone FXP and widths must increase, and stage IDs must be unique");
            }
            xp = milestone.xp;
            width = milestone.width;
        }
        return milestones;
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth,
            animationTicks, starterKit, milestones, rewards, ExpansionMode.CLASSIC, ChunkRules.DEFAULT,
            DimensionRules.DISABLED, SurveyUpgrade.DEFAULT, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth,
            animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules, dimensions, SurveyUpgrade.DEFAULT, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks,
            starterKit, milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades, null, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades, FurnaceRewards furnaceRewards,
                            Map<String, AdvancementReward> advancementRewards) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks,
            starterKit, milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades,
            furnaceRewards, advancementRewards, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades, FurnaceRewards furnaceRewards,
                            Map<String, AdvancementReward> advancementRewards, Map<String, WorldChallenge.Rule> worldChallenges) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks, starterKit,
            milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades, furnaceRewards,
            advancementRewards, worldChallenges, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades, FurnaceRewards furnaceRewards,
                            Map<String, AdvancementReward> advancementRewards, Map<String, WorldChallenge.Rule> worldChallenges,
                            SiegeRules siege) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks, starterKit,
            milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades, furnaceRewards,
            advancementRewards, worldChallenges, siege, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades, FurnaceRewards furnaceRewards,
                            Map<String, AdvancementReward> advancementRewards, Map<String, WorldChallenge.Rule> worldChallenges,
                            SiegeRules siege, PrestigeRules prestige) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks, starterKit,
            milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades, furnaceRewards,
            advancementRewards, worldChallenges, siege, prestige, null);
    }

    public FrontierSettings(int version, Difficulty difficulty, BigDecimal customMultiplier, LockMode difficultyLock,
                            int startingWidth, int maximumWidth, int animationTicks, boolean starterKit,
                            List<Milestone> milestones, List<RewardRule> rewards, ExpansionMode expansionMode,
                            ChunkRules chunkRules, DimensionRules dimensions, SurveyUpgrade surveyUpgrade,
                            List<UpgradeDefinition> upgrades, FurnaceRewards furnaceRewards,
                            Map<String, AdvancementReward> advancementRewards, Map<String, WorldChallenge.Rule> worldChallenges,
                            SiegeRules siege, PrestigeRules prestige, List<CustomWorldChallenge> customChallenges) {
        this(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth, animationTicks, starterKit,
            milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, upgrades, furnaceRewards,
            advancementRewards, worldChallenges, siege, prestige, customChallenges, null);
    }

    public FrontierSettings withDifficulty(Difficulty selected) {
        return withDifficulty(selected, difficultyPresets.withSelected(null));
    }

    public FrontierSettings withDifficultyChoice(String choice) {
        if (DifficultyPresets.validId(choice)) {
            difficultyPresets.definition(choice);
            return withDifficulty(Difficulty.CUSTOM, difficultyPresets.withSelected(choice));
        }
        try {
            return withDifficulty(Difficulty.valueOf(choice.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown Frontier difficulty preset " + choice);
        }
    }

    public FrontierSettings withDifficultyPresets(DifficultyPresets presets) {
        return withDifficulty(difficulty, presets);
    }

    private FrontierSettings withDifficulty(Difficulty selected, DifficultyPresets presets) {
        return new FrontierSettings(version, selected, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules, dimensions,
            surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges, presets);
    }

    public String difficultyChoice() {
        return difficultyPresets.selected() == null ? difficulty.id() : difficultyPresets.selected();
    }

    public List<String> difficultyChoices() {
        return Stream.concat(Arrays.stream(Difficulty.values()).map(Difficulty::id),
            difficultyPresets.definitions().keySet().stream().sorted()).toList();
    }

    public BigDecimal progressionMultiplier() {
        var preset = difficultyPresets.selectedDefinition();
        return preset == null ? customMultiplier : preset.multiplier();
    }

    public FrontierSettings withMilestones(List<Milestone> value) {
        if (milestones.equals(value)) {
            return this;
        }
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, value, rewards, expansionMode, chunkRules, dimensions,
            surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges, difficultyPresets);
    }

    public static boolean isValidCustomMultiplier(BigDecimal value) {
        return value != null && value.scale() <= 6 && value.compareTo(MIN_CUSTOM_MULTIPLIER) >= 0
            && value.compareTo(MAX_CUSTOM_MULTIPLIER) <= 0;
    }

    public FrontierSettings withWorldOptions(Difficulty selected, BigDecimal multiplier, LockMode lock,
                                             int width, boolean includeStarterKit) {
        return new FrontierSettings(version, selected, multiplier, lock, width,
            maximumWidth, animationTicks, includeStarterKit, milestones, rewards, expansionMode, chunkRules, dimensions,
            surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges,
            selected == Difficulty.CUSTOM ? difficultyPresets : difficultyPresets.withSelected(null));
    }

    public FrontierSettings withExpansionMode(ExpansionMode mode) {
        return withTerritoryOptions(mode, startingWidth, maximumWidth, animationTicks, chunkRules);
    }

    public FrontierSettings withTerritoryOptions(ExpansionMode mode, int startingWidth, int maximumWidth,
                                                 int animationTicks, ChunkRules chunkRules) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, Objects.requireNonNull(mode), Objects.requireNonNull(chunkRules),
            dimensions, surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige,
            customChallenges, difficultyPresets);
    }

    public FrontierSettings withDimensions(DimensionRules value) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules, value,
            surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges, difficultyPresets);
    }

    public FrontierSettings withAdvancementRewards(Map<String, AdvancementReward> value) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules,
            dimensions, surveyUpgrade, upgrades, furnaceRewards, value, worldChallenges, siege, prestige, customChallenges, difficultyPresets);
    }

    public FrontierSettings withRewards(List<RewardRule> value) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, value, expansionMode, chunkRules, dimensions,
            surveyUpgrade, upgrades, furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges, difficultyPresets);
    }

    FrontierSettings withUpgrades(List<UpgradeDefinition> value) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules,
            dimensions, surveyUpgrade, value, furnaceRewards, advancementRewards, worldChallenges, siege, prestige,
            customChallenges, difficultyPresets);
    }

    public FrontierSettings withAdditionalUpgrades(List<UpgradeDefinition> additional) {
        if (additional.isEmpty()) {
            return this;
        }
        var catalogue = new LinkedHashMap<String, UpgradeDefinition>();
        upgrades.forEach(upgrade -> catalogue.put(upgrade.id(), upgrade));
        for (var upgrade : additional) {
            var previous = catalogue.putIfAbsent(upgrade.id(), upgrade);
            if (previous != null && !previous.equals(upgrade)) {
                throw new IllegalArgumentException("Conflicting world upgrade " + upgrade.id());
            }
        }
        return catalogue.size() == upgrades.size() ? this : withUpgrades(List.copyOf(catalogue.values()));
    }

    public FrontierSettings withAdditionalChallenges(List<CustomWorldChallenge> additional) {
        if (additional.isEmpty()) {
            return this;
        }
        var catalogue = new LinkedHashMap<String, CustomWorldChallenge>();
        customChallenges.forEach(challenge -> catalogue.put(challenge.id(), challenge));
        for (var challenge : additional) {
            var previous = catalogue.putIfAbsent(challenge.id(), challenge);
            if (previous != null && !previous.equals(challenge)) {
                throw new IllegalArgumentException("Conflicting world challenge " + challenge.id());
            }
        }
        if (catalogue.size() == customChallenges.size()) {
            return this;
        }
        return withChallengeRules(worldChallenges, List.copyOf(catalogue.values()));
    }

    public FrontierSettings withChallengeRules(Map<String, WorldChallenge.Rule> bundled, List<CustomWorldChallenge> custom) {
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth,
            maximumWidth, animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules,
            dimensions, surveyUpgrade, upgrades, furnaceRewards, advancementRewards, bundled, siege, prestige,
            custom, difficultyPresets);
    }

    WorldChallenge.Rule challengeRule(String id) {
        var bundled = worldChallenges.get(id);
        if (bundled != null) {
            return bundled;
        }
        for (var custom : customChallenges) {
            if (custom.id().equals(id)) {
                return custom.rule();
            }
        }
        return null;
    }

    FrontierSettings migrateUpgradeCatalog(int previousVersion) {
        boolean oldBundled = (previousVersion == 0 && upgrades.equals(UpgradeDefinition.reinforcedDefaults(surveyUpgrade)))
            || (previousVersion <= 1 && upgrades.equals(UpgradeDefinition.advancedDefaults(surveyUpgrade)))
            || (previousVersion <= 2 && upgrades.equals(UpgradeDefinition.enchantedDefaults(surveyUpgrade)));
        if (!oldBundled) {
            return this;
        }
        return new FrontierSettings(version, difficulty, customMultiplier, difficultyLock, startingWidth, maximumWidth,
            animationTicks, starterKit, milestones, rewards, expansionMode, chunkRules, dimensions, surveyUpgrade, null,
            furnaceRewards, advancementRewards, worldChallenges, siege, prestige, customChallenges, difficultyPresets);
    }

    public FrontierSettings applyWorldSetup(FrontierSettings setup) {
        if (difficultyLock == LockMode.UNLOCKED) {
            return setup;
        }
        return withWorldOptions(difficulty, customMultiplier, difficultyLock,
            Math.min(setup.startingWidth, maximumWidth), setup.starterKit);
    }

    public long requirement(Milestone milestone) {
        return difficulty.requirement(milestone.xp, progressionMultiplier());
    }

    public int width(Milestone milestone) {
        return Math.clamp(milestone.width, startingWidth, maximumWidth);
    }

    public ProgressionPreview previewProgression(long earnedXp) {
        if (earnedXp < 0) {
            throw new IllegalArgumentException("Frontier XP must be non-negative");
        }
        int current = reachMilestone(0, earnedXp);
        int previous = current;
        while (previous >= 0 && requirement(milestones.get(previous)) == earnedXp) {
            previous--;
        }
        return new ProgressionPreview(current + 1, reachStage(current), width(milestones.get(current)),
            previous < 0 ? OptionalLong.empty() : OptionalLong.of(requirement(milestones.get(previous))),
            current + 1 == milestones.size() ? OptionalLong.empty() : OptionalLong.of(requirement(milestones.get(current + 1))));
    }

    public record ProgressionPreview(int milestonesReached, String stage, int milestoneWidth,
                                     OptionalLong previousThreshold, OptionalLong nextThreshold) {}

    int reachMilestone(int current, long earned) {
        while (current + 1 < milestones.size() && earned >= requirement(milestones.get(current + 1))) {
            current++;
        }
        return current;
    }

    String reachStage(int current) {
        for (int index = current; index >= 0; index--) {
            var step = milestones.get(index);
            if (step.stage() != null) {
                return step.name();
            }
        }
        throw new IllegalStateException("Missing starting Frontier stage.");
    }

    Milestone nextReachMilestone(int current) {
        int reach = width(milestones.get(current));
        for (int index = current + 1; index < milestones.size(); index++) {
            var step = milestones.get(index);
            if (width(step) > reach) {
                return step;
            }
        }
        return null;
    }

    public long reward(Activity activity, String entry, String dimension, Predicate<String> hasTag) {
        var local = dimensions.rule(dimension);
        if (local != null) {
            for (RewardRule rule : local.rewards()) {
                if (rule.applies(activity, entry, dimension, hasTag)) {
                    return rule.xp;
                }
            }
        }
        for (RewardRule rule : rewards) {
            if (rule.applies(activity, entry, dimension, hasTag)) {
                return rule.xp;
            }
        }
        return 0;
    }

    public record FurnaceRewards(int dailyCap, List<String> recipes) {
        public static final FurnaceRewards DEFAULT = new FurnaceRewards(120, List.of(
            "minecraft:iron_ingot_from_smelting_raw_iron",
            "minecraft:copper_ingot_from_smelting_raw_copper",
            "minecraft:gold_ingot_from_smelting_raw_gold"));

        public FurnaceRewards {
            recipes = List.copyOf(recipes);
            if (dailyCap < 1 || dailyCap > 1_000_000 || recipes.size() > 256
                || new HashSet<>(recipes).size() != recipes.size()
                || recipes.stream().anyMatch(recipe -> recipe.length() > 256 || !RESOURCE_ID.matcher(recipe).matches())) {
                throw new IllegalArgumentException("Invalid Frontier furnace rewards");
            }
        }
    }

    public enum Activity {
        MINE, HARVEST, KILL, ADVANCEMENT, BIOME, DIMENSION
    }

    public enum LockMode {
        UNLOCKED, SOFT, PERMANENT
    }

    public enum ExpansionMode {
        CLASSIC, DIRECTIONAL, CHUNK
    }

    public record Milestone(long xp, int width, String stage, String name) {
        public Milestone {
            if (xp < 0 || width < 1 || width > VANILLA_WIDTH
                || (stage == null) != (name == null)
                || (stage != null && (!STAGE_ID.matcher(stage).matches() || name.isBlank() || name.length() > 80))) {
                throw new IllegalArgumentException("Invalid progression milestone");
            }
        }
    }

    public record RewardRule(Activity activity, String selector, String dimension, long xp) {
        public RewardRule {
            Objects.requireNonNull(activity, "activity");
            Objects.requireNonNull(selector, "selector");
            if (xp < 0 || (dimension != null && !RESOURCE_ID.matcher(dimension).matches())) {
                throw new IllegalArgumentException("Invalid reward amount or dimension");
            }
            if (!selector.equals("*") && !selector.matches("[a-z0-9_.-]+:\\*")
                && !RESOURCE_ID.matcher(selector.startsWith("#") ? selector.substring(1) : selector).matches()) {
                throw new IllegalArgumentException("Invalid reward selector " + selector);
            }
        }

        private boolean applies(Activity activity, String entry, String dimension, Predicate<String> hasTag) {
            return this.activity == activity && (this.dimension == null || this.dimension.equals(dimension))
                && matches(entry, hasTag);
        }

        private boolean matches(String entry, Predicate<String> hasTag) {
            if (selector.startsWith("#")) {
                return hasTag.test(selector.substring(1));
            }
            if (selector.endsWith(":*")) {
                return entry.startsWith(selector.substring(0, selector.length() - 1));
            }
            return selector.equals("*") || selector.equals(entry);
        }
    }
}
