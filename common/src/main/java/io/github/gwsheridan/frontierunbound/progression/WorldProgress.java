package io.github.gwsheridan.frontierunbound.progression;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;

public final class WorldProgress {
    public static final int VERSION = 1;
    public static final int DIRECTIONAL_VERSION = 2;
    public static final int CHUNK_VERSION = 3;
    public static final int DIMENSION_VERSION = 4;
    public static final int SURVEY_VERSION = 5;
    public static final int UPGRADE_VERSION = 6;
    static final int CURRENT_UPGRADE_CATALOG = 3;
    private static final long FURNACE_PERIOD_TICKS = 24_000;
    private static final String FOUNDRY_SHIFT = "foundry/full_shift";
    public static final int FORTUNE_BONUS = 10;

    private final int version;
    private final int upgradeCatalogVersion = CURRENT_UPGRADE_CATALOG;
    private FrontierSettings settings;
    private final Origin origin;
    private long earnedXp;
    private long spendableXp;
    private int milestone;
    private TerritoryBounds bounds;
    private final ChunkTerritory chunks;
    private final Map<UUID, Long> contributions;
    private final Set<String> claims;
    private final Map<String, Integer> challengeCounts;
    private final Map<String, Set<Long>> placedBlocks;
    private final Map<String, DimensionProgress> dimensions;
    private final Set<String> upgrades;
    private FurnaceBudget furnaceBudget;
    private DifficultyHistory difficultyHistory;
    private long siegeReadyAt;
    private final TeamLedger teams;
    private final IndividualProgress individual;
    private final CompetitiveProgress competitive;
    private final HybridProgress hybrid;
    private final PrestigeProgress prestige;

    WorldProgress(int version, FrontierSettings settings, Origin origin, long earnedXp, long spendableXp,
                  int milestone, Map<UUID, Long> contributions, Set<String> claims,
                  Map<String, Set<Long>> placedBlocks, TerritoryBounds bounds, ChunkTerritory chunks,
                  Map<String, DimensionProgress> dimensions, Set<String> upgrades, FurnaceBudget furnaceBudget,
                  DifficultyHistory difficultyHistory, Map<String, Integer> challengeCounts, long siegeReadyAt,
                  TeamLedger teams, IndividualProgress individual, CompetitiveProgress competitive, HybridProgress hybrid,
                  PrestigeProgress prestige) {
        this.version = version;
        this.settings = Objects.requireNonNull(settings, "settings");
        settings.difficultyPresets().selectedDefinition();
        this.origin = Objects.requireNonNull(origin, "origin");
        this.upgrades = upgrades == null || upgrades.isEmpty() ? null : Set.copyOf(upgrades);
        boolean legacySurvey = version == SURVEY_VERSION && Set.of(SurveyUpgrade.ID).equals(this.upgrades)
            && UpgradeDefinition.legacySurvey(settings.surveyUpgrade()).equals(upgrade(SurveyUpgrade.ID));
        int expectedVersion = this.upgrades == null ? versionFor(settings) : UPGRADE_VERSION;
        if ((version != expectedVersion && !legacySurvey)
            || (settings.expansionMode() == FrontierSettings.ExpansionMode.DIRECTIONAL) != (bounds != null)
            || (settings.expansionMode() == FrontierSettings.ExpansionMode.CHUNK) != (chunks != null)
            || settings.dimensions().enabled() != (dimensions != null)
            || earnedXp < 0 || spendableXp < 0 || spendableXp > earnedXp || siegeReadyAt < 0
            || milestone < 0 || milestone >= settings.milestones().size()) {
            throw new IllegalArgumentException("Invalid Frontier progression data");
        }
        this.earnedXp = earnedXp;
        this.spendableXp = spendableXp;
        this.milestone = milestone;
        this.siegeReadyAt = siegeReadyAt;
        this.teams = teams == null ? new TeamLedger() : teams.copy();
        this.teams.validate(settings);
        this.individual = individual == null ? new IndividualProgress() : individual.copy();
        this.individual.validate(settings, contributions);
        this.competitive = competitive == null ? new CompetitiveProgress() : competitive.copy();
        this.competitive.validate(settings, contributions, this.teams, earnedXp);
        this.hybrid = hybrid == null ? new HybridProgress() : hybrid.copy();
        this.hybrid.validate(contributions);
        this.prestige = prestige == null ? new PrestigeProgress() : prestige.copy();
        this.prestige.validate(contributions, completed());
        int modes = (this.teams.enabled() ? 1 : 0) + (this.individual.enabled() ? 1 : 0)
            + (this.competitive.enabled() ? 1 : 0) + (this.hybrid.enabled() ? 1 : 0);
        if (modes > 1) {
            throw new IllegalArgumentException("Only one Frontier multiplayer mode can be active");
        }
        this.difficultyHistory = difficultyHistory == null ? DifficultyHistory.legacy(settings) : difficultyHistory;
        if ((!completed() || settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT)
            && !this.difficultyHistory.presets().contains(settings.difficulty())) {
            throw new IllegalArgumentException("Saved Frontier difficulty is missing from its history");
        }
        if (furnaceBudget != null && (furnaceBudget.used() > settings.furnaceRewards().dailyCap()
            || furnaceBudget.used() > earnedXp)) {
            throw new IllegalArgumentException("Invalid saved Frontier furnace budget");
        }
        this.furnaceBudget = furnaceBudget;
        this.bounds = bounds;
        this.chunks = chunks;
        if (this.upgrades != null) {
            for (String id : this.upgrades) {
                var definition = upgrade(id);
                if (definition == null || !this.upgrades.containsAll(definition.requires())
                    || (definition.effect() == UpgradeDefinition.Effect.CHUNK_DISCOUNT
                        && (chunks == null || chunks.bootstrap()))
                    || (definition.effect() == UpgradeDefinition.Effect.NETHER_MILESTONE_DISCOUNT
                        && settings.dimensions().rule(DimensionRules.NETHER) == null)) {
                    throw new IllegalArgumentException("Invalid saved world upgrade " + id);
                }
            }
        }
        this.dimensions = dimensions == null ? null : new HashMap<>(dimensions);
        if (this.dimensions != null) {
            if (this.dimensions.size() > DimensionRules.MAX_DIMENSIONS) {
                throw new IllegalArgumentException("Too many saved Frontier dimensions.");
            }
            this.dimensions.forEach((id, state) -> {
                var rule = settings.dimensions().rule(id);
                if (rule == null || state.step() >= rule.steps().size() || earnedXp < rule.entryXp()
                    || (rule.mode() == DimensionRules.Mode.SHARED && state.earned() != 0)
                    || (DimensionRules.END.equals(id) && (state.origin().x() != 0 || state.origin().z() != 0))) {
                    throw new IllegalArgumentException("Invalid saved Frontier dimension " + id);
                }
            });
        }
        if (chunks != null) {
            chunks.validate(originChunk(), settings.chunkRules());
        }
        if (bounds != null) {
            var start = TerritoryBounds.start(origin, settings.startingWidth());
            if (bounds.minX() > start.minX() || bounds.minZ() > start.minZ()
                || bounds.maxX() < start.maxX() || bounds.maxZ() < start.maxZ()
                || allocatedWidth() > settings.width(settings.milestones().get(milestone))) {
                throw new IllegalArgumentException("Directional territory does not match earned milestones");
            }
        }
        this.contributions = new HashMap<>(contributions);
        this.claims = new HashSet<>(claims);
        this.challengeCounts = new HashMap<>();
        if (challengeCounts != null) {
            challengeCounts.forEach((id, count) -> {
                var rule = settings.challengeRule(id);
                if (rule == null || count == null || count <= 0 || count > rule.target()) {
                    throw new IllegalArgumentException("Invalid saved world challenge " + id);
                }
                this.challengeCounts.put(id, count);
            });
        }
        rememberFoundryShift();
        this.placedBlocks = new HashMap<>();
        placedBlocks.forEach((dimension, positions) -> this.placedBlocks.put(dimension, new HashSet<>(positions)));
        if (this.contributions.values().stream().anyMatch(value -> value == null || value < 0 || value > earnedXp)
            || this.claims.contains(null)) {
            throw new IllegalArgumentException("Invalid Frontier contribution or reward claim");
        }
    }

    public static WorldProgress start(FrontierSettings settings, Origin origin) {
        int version = versionFor(settings);
        var bounds = settings.expansionMode() == FrontierSettings.ExpansionMode.DIRECTIONAL
            ? TerritoryBounds.start(origin, settings.startingWidth()) : null;
        return new WorldProgress(version, settings, origin, 0, 0, 0, Map.of(), Set.of(), Map.of(), bounds,
            settings.expansionMode() == FrontierSettings.ExpansionMode.CHUNK ? ChunkTerritory.BOOTSTRAP : null,
            settings.dimensions().enabled() ? Map.of() : null, null, null, DifficultyHistory.started(settings.difficulty()),
            null, 0, null, null, null, null, null);
    }

    private static int versionFor(FrontierSettings settings) {
        if (settings.dimensions().enabled()) {
            return DIMENSION_VERSION;
        }
        return switch (settings.expansionMode()) {
            case CLASSIC -> VERSION;
            case DIRECTIONAL -> DIRECTIONAL_VERSION;
            case CHUNK -> CHUNK_VERSION;
        };
    }

    public FrontierSettings settings() {
        return settings;
    }

    public Origin origin() {
        return origin;
    }

    public long earnedXp() {
        return earnedXp;
    }

    public long spendableXp() {
        return spendableXp;
    }

    public Map<UUID, Long> contributions() {
        return Map.copyOf(contributions);
    }

    public long contribution(UUID player) {
        return contributions.getOrDefault(player, 0L);
    }

    public TeamLedger teams() {
        return teams;
    }

    public IndividualProgress individual() {
        return individual;
    }

    public CompetitiveProgress competitive() {
        return competitive;
    }

    public HybridProgress hybrid() {
        return hybrid;
    }

    public PrestigeProgress.View prestige(UUID player) {
        return prestige.view(player, settings.prestige(), completed());
    }

    public boolean hasWorldExplorer(UUID player) {
        return hasPrestigeRank(player, PrestigeProgress.Rank.WORLD_EXPLORER);
    }

    public WorldProgress withWorldExplorer(UUID player) {
        return withPrestigeClaim(player, PrestigeProgress.Rank.WORLD_EXPLORER);
    }

    public boolean hasPrestigeRank(UUID player, PrestigeProgress.Rank rank) {
        return prestige.hasRank(player, rank);
    }

    public WorldProgress withPrestigeClaim(UUID player, PrestigeProgress.Rank rank) {
        var updated = prestige.copy();
        updated.claim(player, rank, settings.prestige(), completed());
        return new WorldProgress(version, settings, origin, earnedXp, spendableXp, milestone,
            contributions, claims, placedBlocks, bounds, chunks, dimensions, upgrades, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, teams, individual, competitive, hybrid, updated);
    }

    public boolean restrictedReach() {
        return teams.enabled() || individual.enabled() || competitive.enabled();
    }

    public int playerReach(UUID player) {
        if (competitive.enabled()) {
            return competitive.reach(player, teams, settings);
        }
        return individual.enabled() ? individual.reach(player, settings) : teams.reach(player, settings);
    }

    public WorldProgress withTeams(TeamLedger updated) {
        return withMultiplayer(updated, updated.enabled() && individual.enabled() ? individual.withMode(false) : individual,
            updated.enabled() && competitive.enabled() ? competitive.withFormat(null) : competitive,
            updated.enabled() && hybrid.enabled() ? hybrid.withMode(false) : hybrid);
    }

    public WorldProgress withIndividualMode(boolean enabled) {
        return withMultiplayer(enabled && teams.enabled() ? teams.withMode(false) : teams, individual.withMode(enabled),
            enabled && competitive.enabled() ? competitive.withFormat(null) : competitive,
            enabled && hybrid.enabled() ? hybrid.withMode(false) : hybrid);
    }

    public WorldProgress withCompetition(CompetitiveProgress.Format format) {
        return withMultiplayer(format != null && teams.enabled() ? teams.withMode(false) : teams,
            format != null && individual.enabled() ? individual.withMode(false) : individual, competitive.withFormat(format),
            format != null && hybrid.enabled() ? hybrid.withMode(false) : hybrid);
    }

    public WorldProgress withHybridMode(boolean enabled) {
        return withMultiplayer(enabled && teams.enabled() ? teams.withMode(false) : teams,
            enabled && individual.enabled() ? individual.withMode(false) : individual,
            enabled && competitive.enabled() ? competitive.withFormat(null) : competitive, hybrid.withMode(enabled));
    }

    public WorldProgress withHybridReward(UUID player, HybridProgress.Reward reward) {
        var updated = hybrid.copy();
        updated.claim(player, reward);
        return withMultiplayer(teams, individual, competitive, updated);
    }

    private WorldProgress withMultiplayer(TeamLedger nextTeams, IndividualProgress nextIndividual,
                                         CompetitiveProgress nextRace, HybridProgress nextHybrid) {
        var copy = new WorldProgress(version, settings, origin, earnedXp, spendableXp, milestone,
            contributions, claims, placedBlocks, bounds, chunks, dimensions, upgrades, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, nextTeams, nextIndividual, nextRace, nextHybrid, prestige);
        copy.teams.updateDifficulty(settings);
        copy.individual.updateDifficulty(settings);
        copy.competitive.updateDifficulty(settings);
        return copy;
    }

    public int milestone() {
        return milestone;
    }

    public int width() {
        if (chunks != null) {
            return chunks.bootstrap() ? 1 : ChunkCell.SIZE;
        }
        return bounds == null ? settings.width(settings.milestones().get(milestone)) : bounds.width();
    }

    public int depth() {
        return bounds == null ? width() : bounds.depth();
    }

    public TerritoryBounds bounds() {
        return bounds;
    }

    public ChunkMap chunkMap() {
        if (chunks == null) {
            return null;
        }
        var rules = settings.chunkRules();
        return new ChunkMap(chunks, new ChunkRules(rules.bootstrapCost(), neighbouringChunkCost(),
            rules.maxChunks(), rules.adjacency()));
    }

    public UpgradeDefinition upgrade(String id) {
        for (var definition : settings.upgrades()) {
            if (definition.id().equals(id)) {
                return definition;
            }
        }
        return null;
    }

    public boolean ownsUpgrade(String id) {
        return upgrades != null && upgrades.contains(id);
    }

    public void appendUpgradeDefinitions(List<UpgradeDefinition> additional) {
        if (additional.isEmpty()) {
            return;
        }
        var definitions = new ArrayList<>(settings.upgrades());
        definitions.addAll(additional);
        settings = settings.withUpgrades(definitions);
    }

    public UpgradeDefinition.Status upgradeStatus(UpgradeDefinition definition) {
        if (ownsUpgrade(definition.id())) {
            return UpgradeDefinition.Status.OWNED;
        }
        if (definition.effect() == UpgradeDefinition.Effect.CHUNK_DISCOUNT) {
            if (chunks == null) {
                return UpgradeDefinition.Status.WRONG_MODE;
            }
            var rules = settings.chunkRules();
            if (chunks.unlocked().size() >= rules.maxChunks()) {
                return UpgradeDefinition.Status.TERRITORY_FULL;
            }
            if (chunks.bootstrap()) {
                return UpgradeDefinition.Status.STARTING_CHUNK;
            }
        }
        for (String required : definition.requires()) {
            if (!ownsUpgrade(required)) {
                return UpgradeDefinition.Status.PREREQUISITE;
            }
        }
        if (definition.effect() == UpgradeDefinition.Effect.CHUNK_DISCOUNT
            && projectedChunkCost(definition) == neighbouringChunkCost()) {
            return UpgradeDefinition.Status.NO_EFFECT;
        }
        if (definition.effect() == UpgradeDefinition.Effect.NETHER_MILESTONE_DISCOUNT) {
            var rule = settings.dimensions().rule(DimensionRules.NETHER);
            if (rule == null) {
                return UpgradeDefinition.Status.NETHER_INACTIVE;
            }
            int current = dimensionDiscount(DimensionRules.NETHER);
            var state = dimension(DimensionRules.NETHER);
            int step = state == null ? 0 : state.step();
            if (definition.value() <= current || rule.steps().subList(step + 1, rule.steps().size()).stream()
                .noneMatch(next -> rule.requirement(next, settings, definition.value()) < rule.requirement(next, settings, current))) {
                return UpgradeDefinition.Status.NETHER_NO_EFFECT;
            }
        }
        if (definition.effect() == UpgradeDefinition.Effect.FURNACE_REWARD
            && settings.furnaceRewards().recipes().isEmpty()) {
            return UpgradeDefinition.Status.FURNACE_INACTIVE;
        }
        return UpgradeDefinition.Status.AVAILABLE;
    }

    public WorldProgress purchasedUpgradeCopy(String id, long quotedCost, NexusTier tier) {
        var definition = upgrade(id);
        if (definition == null) {
            throw new IllegalStateException("Unknown world upgrade " + id + ".");
        }
        if (!tier.supports(definition.tier())) {
            throw new IllegalStateException("Use a Nexus of the required tier within reach.");
        }
        var status = upgradeStatus(definition);
        if (status != UpgradeDefinition.Status.AVAILABLE) {
            throw new IllegalStateException(switch (status) {
                case OWNED -> definition.name() + " is already unlocked.";
                case PREREQUISITE -> "Unlock the required world upgrades first.";
                case WRONG_MODE -> "This upgrade requires Chunk Unlocks territory mode.";
                case STARTING_CHUNK -> "Unlock the full starting chunk first.";
                case TERRITORY_FULL -> "This world has reached its chunk limit.";
                case NO_EFFECT -> "This upgrade would not reduce the current chunk price.";
                case NETHER_INACTIVE -> "Enable Dimension Progression with a Nether rule to buy this upgrade.";
                case NETHER_NO_EFFECT -> "This upgrade would not lower any remaining Nether milestone.";
                case FURNACE_INACTIVE -> "Enable at least one furnace reward recipe to buy this upgrade.";
                case ADDON_UNAVAILABLE -> "Install the mod that provides this upgrade.";
                case AVAILABLE -> throw new AssertionError(status);
            });
        }
        if (quotedCost != definition.price()) {
            throw new IllegalStateException("The upgrade price changed. Review the upgrade again.");
        }
        if (spendableXp < quotedCost) {
            throw new IllegalStateException("There is not enough spendable Frontier XP.");
        }
        var purchased = new HashSet<>(upgrades == null ? Set.<String>of() : upgrades);
        purchased.add(id);
        var upgraded = new WorldProgress(UPGRADE_VERSION, settings, origin, earnedXp, spendableXp - quotedCost, milestone,
            contributions, claims, placedBlocks, bounds, chunks, dimensions, purchased, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, teams, individual, competitive, hybrid, prestige);
        if (definition.effect() == UpgradeDefinition.Effect.NETHER_MILESTONE_DISCOUNT) {
            upgraded.dimensions.computeIfPresent(DimensionRules.NETHER, upgraded::advanceDimension);
        }
        return upgraded;
    }

    public long neighbouringChunkCost() {
        return UpgradeDefinition.discountedCost(settings.chunkRules().cost(), strongestEffect(UpgradeDefinition.Effect.CHUNK_DISCOUNT));
    }

    public long projectedChunkCost(UpgradeDefinition definition) {
        int percent = Math.max(definition.value(), strongestEffect(UpgradeDefinition.Effect.CHUNK_DISCOUNT));
        return UpgradeDefinition.discountedCost(settings.chunkRules().cost(), percent);
    }

    public long improvedReward(FrontierSettings.Activity activity, long reward) {
        if (reward <= 0) {
            return reward;
        }
        var effect = switch (activity) {
            case MINE -> UpgradeDefinition.Effect.MINING_BONUS;
            case HARVEST -> UpgradeDefinition.Effect.HARVEST_BONUS;
            case KILL -> UpgradeDefinition.Effect.COMBAT_BONUS;
            case BIOME -> UpgradeDefinition.Effect.BIOME_BONUS;
            default -> null;
        };
        return effect == null ? reward : reward + Math.min(Long.MAX_VALUE - reward, strongestEffect(effect));
    }

    public long fortuneReward(long reward, IntSupplier percentRoll) {
        int chance = strongestEffect(UpgradeDefinition.Effect.FORTUNE_CHANCE);
        return reward > 0 && chance > 0 && percentRoll.getAsInt() < chance
            ? reward + Math.min(Long.MAX_VALUE - reward, FORTUNE_BONUS) : reward;
    }

    public int furnaceRemaining(long gameTime) {
        int used = furnaceBudget == null || furnacePeriod(gameTime) > furnaceBudget.period() ? 0 : furnaceBudget.used();
        return settings.furnaceRewards().dailyCap() - used;
    }

    public boolean hasEarnedFurnaceReward() {
        return furnaceBudget != null;
    }

    public boolean hasCompletedFoundryShift() {
        return claims.contains(FOUNDRY_SHIFT);
    }

    private void rememberFoundryShift() {
        if (furnaceBudget != null && furnaceBudget.used() == settings.furnaceRewards().dailyCap()) {
            claim(FOUNDRY_SHIFT);
        }
    }

    public long awardFurnace(String recipe, long gameTime) {
        if (!settings.furnaceRewards().recipes().contains(recipe)) {
            return 0;
        }
        int remaining = furnaceRemaining(gameTime);
        int reward = Math.min(remaining, strongestEffect(UpgradeDefinition.Effect.FURNACE_REWARD));
        int credited = (int) award(null, reward);
        if (credited > 0) {
            long period = Math.max(furnacePeriod(gameTime), furnaceBudget == null ? 0 : furnaceBudget.period());
            int used = settings.furnaceRewards().dailyCap() - remaining + credited;
            furnaceBudget = new FurnaceBudget(period, used);
            rememberFoundryShift();
        }
        return credited;
    }

    private static long furnacePeriod(long gameTime) {
        return Math.max(0, gameTime) / FURNACE_PERIOD_TICKS;
    }

    record FurnaceBudget(long period, int used) {
        FurnaceBudget {
            if (period < 0 || used <= 0) {
                throw new IllegalArgumentException("Invalid Frontier furnace budget");
            }
        }
    }

    private int strongestEffect(UpgradeDefinition.Effect effect) {
        int strongest = 0;
        if (upgrades != null) {
            for (var definition : settings.upgrades()) {
                if (definition.effect() == effect && upgrades.contains(definition.id())) {
                    strongest = Math.max(strongest, definition.value());
                }
            }
        }
        return strongest;
    }

    public float reduceHostileDamage(float damage) {
        return damage * ((100 - strongestEffect(UpgradeDefinition.Effect.HOSTILE_DAMAGE_REDUCTION)) / 100.0F);
    }

    int dimensionDiscount(String id) {
        return DimensionRules.NETHER.equals(id) ? strongestEffect(UpgradeDefinition.Effect.NETHER_MILESTONE_DISCOUNT) : 0;
    }

    private DimensionProgress advanceDimension(String id, DimensionProgress state) {
        return state.advance(settings.dimensions().rule(id), earnedXp, settings, dimensionDiscount(id));
    }

    public boolean customTerritory() {
        return bounds != null || chunks != null;
    }

    public DimensionProgress dimension(String id) {
        return dimensions == null ? null : dimensions.get(id);
    }

    public boolean canEnter(String id) {
        var rule = settings.dimensions().rule(id);
        return rule == null || (earnedXp >= rule.entryXp()
            && (dimension(id) != null || dimensions.size() < DimensionRules.MAX_DIMENSIONS));
    }

    public boolean enterDimension(String id, Origin arrival) {
        var rule = settings.dimensions().rule(id);
        if (rule == null || dimension(id) != null || !canEnter(id)) {
            return false;
        }
        Origin anchor = DimensionRules.END.equals(id) ? new Origin(0, arrival.y(), 0) : arrival;
        dimensions.put(id, advanceDimension(id, new DimensionProgress(anchor, 0, 0, 0)));
        return true;
    }

    public long awardDimension(String id, long amount) {
        var rule = settings.dimensions().rule(id);
        var state = dimension(id);
        if (rule == null || rule.mode() == DimensionRules.Mode.SHARED || state == null || amount <= 0) {
            return 0;
        }
        long credited = Math.min(Long.MAX_VALUE - state.earned(), amount);
        if (credited > 0) {
            dimensions.put(id, advanceDimension(id, new DimensionProgress(state.origin(), state.earned() + credited,
                state.spendable() + credited, state.step())));
        }
        return credited;
    }

    public boolean chunkUnlockReady() {
        var map = chunkMap();
        return map != null && !map.full() && spendableXp >= map.cost();
    }

    public ChunkCell originChunk() {
        return ChunkCell.at(origin.x(), origin.z());
    }

    public boolean contains(double x, double z) {
        if (chunks != null) {
            return chunks.contains(origin.x(), origin.z(), x, z);
        }
        return bounds == null || bounds.contains(x, z);
    }

    long reachableArea(int reach) {
        var scope = TerritoryBounds.start(origin, reach);
        if (chunks == null && bounds == null) {
            int size = width();
            int limit = TerritoryBounds.LIMIT;
            if (size == FrontierSettings.VANILLA_WIDTH) {
                return scope.overlapArea(-limit, -limit, limit, limit);
            }
            // Classic centers its border on the origin block's center. Score block centers within the final border.
            int lowerHalf = size / 2;
            int upperHalf = (size + 1) / 2;
            return scope.overlapArea(Math.max(-limit, origin.x() - lowerHalf), Math.max(-limit, origin.z() - lowerHalf),
                Math.min(limit, origin.x() + upperHalf), Math.min(limit, origin.z() + upperHalf));
        }
        if (bounds != null) {
            return scope.overlapArea(bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ());
        }
        if (chunks.bootstrap()) {
            return 1;
        }
        long area = 0;
        for (var cell : chunks.unlocked()) {
            int x = cell.x() * ChunkCell.SIZE;
            int z = cell.z() * ChunkCell.SIZE;
            area += scope.overlapArea(x, z, x + ChunkCell.SIZE, z + ChunkCell.SIZE);
        }
        return area;
    }

    public int allocatedWidth() {
        return bounds == null ? width() : bounds.width() + bounds.depth() - settings.startingWidth();
    }

    public int nextDirectionalMilestone() {
        if (bounds == null) {
            return -1;
        }
        int allocated = allocatedWidth();
        var milestones = settings.milestones();
        for (int i = 1; i < milestones.size(); i++) {
            if (settings.width(milestones.get(i)) > allocated) {
                return i;
            }
        }
        return -1;
    }

    public boolean directionalExpansionReady() {
        int next = nextDirectionalMilestone();
        return next >= 0 && next <= milestone;
    }

    private void expand(TerritoryBounds.Edge edge, int expectedAllocation) {
        if (bounds == null) {
            throw new IllegalStateException("This world needs Directional expansion to extend an edge.");
        }
        int next = nextDirectionalMilestone();
        if (next < 0 || next > milestone) {
            throw new IllegalStateException("Earn the next territory milestone before expanding.");
        }
        int allocated = allocatedWidth();
        if (allocated != expectedAllocation) {
            throw new IllegalStateException("The territory changed. Review a new preview before expanding.");
        }
        var expanded = bounds.expand(edge, settings.width(settings.milestones().get(next)) - allocated);
        if (expanded.equals(bounds)) {
            throw new IllegalStateException("Choose an edge with room to grow.");
        }
        bounds = expanded;
    }

    public WorldProgress expandedCopy(TerritoryBounds.Edge edge, int expectedAllocation) {
        var copy = new WorldProgress(version, settings, origin, earnedXp, spendableXp, milestone,
            contributions, claims, placedBlocks, bounds, chunks, dimensions, upgrades, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, teams, individual, competitive, hybrid, prestige);
        copy.expand(edge, expectedAllocation);
        return copy;
    }

    public WorldProgress claimedCopy(ChunkCell cell, long quotedCost) {
        ChunkMap map = chunkMap();
        if (map == null) {
            throw new IllegalStateException("This world needs Chunk Unlocks to claim chunks.");
        }
        String error = switch (map.status(cell, originChunk())) {
            case AVAILABLE -> null;
            case UNLOCKED -> "That chunk is already unlocked.";
            case OUTSIDE_WORLD -> "That chunk is outside the world limits.";
            case FULL -> "This world has reached its chunk limit.";
            case NEEDS_ORIGIN -> "Unlock the full starting chunk first.";
            case NOT_ADJACENT -> "Choose a chunk that borders your unlocked territory.";
        };
        if (error != null) {
            throw new IllegalStateException(error);
        }
        if (quotedCost != map.cost()) {
            throw new IllegalStateException("The unlock price changed. Review the map again.");
        }
        if (spendableXp < quotedCost) {
            throw new IllegalStateException("There is not enough spendable Frontier XP.");
        }
        return new WorldProgress(version, settings, origin, earnedXp, spendableXp - quotedCost, milestone,
            contributions, claims, placedBlocks, null, chunks.with(cell), dimensions, upgrades, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, teams, individual, competitive, hybrid, prestige);
    }

    public FrontierSettings.Milestone stage() {
        for (int index = milestone; index >= 0; index--) {
            var candidate = settings.milestones().get(index);
            if (candidate.stage() != null) {
                return candidate;
            }
        }
        throw new IllegalStateException("Missing origin stage");
    }

    public WorldProgress advancementRewardCopy(UUID player, String id) {
        var reward = settings.advancementRewards().get(id);
        if (reward == null || reward.xp() == 0 || earnedXp == Long.MAX_VALUE || claimedWorldAdvancement(id)) {
            return null;
        }
        boolean shared = reward.scope() == AdvancementReward.Scope.WORLD;
        String claimKey = shared ? "advancement/world/" + id : playerAdvancementClaim(player, id);
        if (claims.contains(claimKey) || (shared && claims.stream()
            .anyMatch(key -> key.startsWith("advancement/") && key.endsWith("/" + id)))) {
            return null;
        }
        var updated = new WorldProgress(version, settings, origin, earnedXp, spendableXp, milestone,
            contributions, claims, placedBlocks, bounds, chunks, dimensions, upgrades, furnaceBudget,
            difficultyHistory, challengeCounts, siegeReadyAt, teams, individual, competitive, hybrid, prestige);
        updated.claim(claimKey);
        updated.award(shared ? null : player, reward.xp());
        return updated;
    }

    public boolean claimedWorldAdvancement(String id) {
        return claims.contains("advancement/world/" + id);
    }

    public static String playerAdvancementClaim(UUID player, String id) {
        return "advancement/" + player + "/" + id;
    }

    public boolean claim(String key) {
        return claims.add(Objects.requireNonNull(key, "key"));
    }

    public long completeGuardian() {
        return claim("guardian/first_victory") ? award(null, GuardianBalance.FIRST_VICTORY_XP) : 0;
    }

    public long siegeReadyAt() {
        return siegeReadyAt;
    }

    public long completeSiege(long now, SiegeRules rules) {
        if (now < siegeReadyAt) {
            throw new IllegalStateException("The Frontier Siege is on cooldown.");
        }
        siegeReadyAt = now + rules.cooldownSeconds() * 20L;
        return award(null, rules.victoryXp());
    }

    public int challengeCount(WorldChallenge challenge) {
        return challengeCount(challenge.id());
    }

    public int challengeCount(String id) {
        return challengeCounts.getOrDefault(id, 0);
    }

    public List<WorldChallenge.Status> challenges() {
        return WorldChallenge.CATALOG.stream()
            .filter(challenge -> challenge.rule(settings).target() > 0)
            .map(challenge -> new WorldChallenge.Status(challenge, challengeCount(challenge), challenge.rule(settings)))
            .toList();
    }

    public List<CustomWorldChallenge.Status> customChallenges() {
        return settings.customChallenges().stream()
            .map(challenge -> new CustomWorldChallenge.Status(challenge, challengeCount(challenge.id())))
            .toList();
    }

    public boolean recordChallenge(WorldChallenge challenge) {
        return switch (challenge) {
            case BIOMES, WORKSHOPS, WAYSTONES, RAIL_CHUNKS, LAMPS, ANCHORS, BRIDGES, END_LIGHTS,
                 COPPER_SEAL, RAIL_EXCURSIONS, DRY_DOCKS, LAVA_CROSSINGS, SIGNAL_FIRES, VOID_SURVEY ->
                throw new IllegalArgumentException("This world challenge requires a distinct ID");
            default -> incrementChallenge(challenge);
        };
    }

    public boolean recordChallengeBiome(String biome) {
        return incrementDistinctChallenge(WorldChallenge.BIOMES, "challenge/overworld_biome/",
            Objects.requireNonNull(biome, "biome"));
    }

    public boolean recordChallengeWorkstation(String block) {
        return WorldChallenge.WORKSTATION_IDS.contains(block)
            && incrementDistinctChallenge(WorldChallenge.WORKSHOPS, "challenge/workstation/", block);
    }

    public boolean recordChallengeChunk(WorldChallenge challenge, ChunkCell chunk) {
        String prefix = switch (challenge) {
            case WAYSTONES -> "challenge/waystone_chunk/";
            case RAIL_CHUNKS -> "challenge/rail_chunk/";
            case LAMPS -> "challenge/lamp_chunk/";
            case ANCHORS -> "challenge/anchor_chunk/";
            case BRIDGES -> "challenge/bridge_chunk/";
            case END_LIGHTS -> "challenge/end_light_chunk/";
            case COPPER_SEAL -> "challenge/copper_seal_chunk/";
            case RAIL_EXCURSIONS -> "challenge/rail_excursion_chunk/";
            case DRY_DOCKS -> "challenge/dry_dock_chunk/";
            case LAVA_CROSSINGS -> "challenge/lava_crossing_chunk/";
            case SIGNAL_FIRES -> "challenge/signal_fire_chunk/";
            case VOID_SURVEY -> "challenge/void_survey_chunk/";
            default -> throw new IllegalArgumentException("This world challenge does not track distinct chunks");
        };
        return incrementDistinctChallenge(challenge, prefix, chunk.x() + "/" + chunk.z());
    }

    private boolean incrementDistinctChallenge(WorldChallenge challenge, String prefix, String entry) {
        return challengeCount(challenge) < challenge.rule(settings).target()
            && claim(prefix + entry)
            && incrementChallenge(challenge);
    }

    private boolean incrementChallenge(WorldChallenge challenge) {
        return incrementChallenge(challenge.id(), challenge.rule(settings));
    }

    public boolean recordCustomChallenge(String id) {
        var rule = id == null || id.indexOf(':') < 0 ? null : settings.challengeRule(id);
        if (rule == null) {
            throw new IllegalArgumentException("Unknown custom world challenge " + id);
        }
        return incrementChallenge(id, rule);
    }

    private boolean incrementChallenge(String id, WorldChallenge.Rule rule) {
        int count = challengeCount(id);
        if (count >= rule.target()) {
            return false;
        }
        challengeCounts.put(id, count + 1);
        return true;
    }

    public boolean trackPlacement(String dimension, long position) {
        return placedBlocks.computeIfAbsent(dimension, ignored -> new HashSet<>()).add(position);
    }

    public boolean removePlacement(String dimension, long position) {
        Set<Long> positions = placedBlocks.get(dimension);
        if (positions == null || !positions.remove(position)) {
            return false;
        }
        if (positions.isEmpty()) {
            placedBlocks.remove(dimension);
        }
        return true;
    }

    public long award(UUID player, long amount) {
        if (amount <= 0) {
            return 0;
        }
        long credited = Math.min(Long.MAX_VALUE - earnedXp, amount);
        earnedXp += credited;
        spendableXp = Math.min(earnedXp, spendableXp + credited);
        if (player != null && credited > 0) {
            contributions.merge(player, credited, Long::sum);
            teams.credit(player, credited, settings);
            individual.credit(player, credited, settings);
            competitive.credit(player, credited, teams, settings);
            hybrid.credit(player, credited);
            if (settings.prestige().enabled() && completed()) {
                prestige.credit(player, credited);
            }
        }
        advance();
        return credited;
    }

    public boolean spend(long amount) {
        if (amount <= 0 || amount > spendableXp) {
            return false;
        }
        spendableXp -= amount;
        return true;
    }

    public boolean completed() {
        return milestone == settings.milestones().size() - 1;
    }

    public Difficulty masteredDifficulty() {
        return completed() ? difficultyHistory.masteredPreset() : null;
    }

    public void changeDifficulty(Difficulty selected, boolean confirmed) {
        changeDifficulty(selected.id(), confirmed);
    }

    public void changeDifficulty(String choice, boolean confirmed) {
        var selected = settings.withDifficultyChoice(choice);
        if (settings.difficultyChoice().equals(selected.difficultyChoice())) {
            return;
        }
        if (settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT
            || (settings.difficultyLock() == FrontierSettings.LockMode.SOFT && !confirmed)) {
            throw new IllegalStateException("The saved world difficulty is locked");
        }
        if (!completed()) {
            difficultyHistory = difficultyHistory.withPreset(selected.difficulty());
        }
        settings = selected;
        teams.updateDifficulty(settings);
        individual.updateDifficulty(settings);
        competitive.updateDifficulty(settings);
        advance();
    }

    private void advance() {
        milestone = settings.reachMilestone(milestone, earnedXp);
        if (dimensions != null) {
            dimensions.replaceAll(this::advanceDimension);
        }
    }

    public record Origin(int x, int y, int z) {
        public Origin {
            if (Math.abs((long) x) > 29_999_983 || Math.abs((long) z) > 29_999_983 || y < -2048 || y > 2047) {
                throw new IllegalArgumentException("Invalid Frontier origin");
            }
        }
    }
}
