package io.github.gwsheridan.frontierunbound.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProgressionTest {
    @TempDir Path directory;

    @Test
    void defaultsHaveTenStagesAndAllEarlyWidthMilestones() throws IOException {
        var settings = defaults();
        assertEquals(10, settings.milestones().stream().filter(milestone -> milestone.stage() != null).count());
        assertEquals(List.of(1, 3, 5, 7, 9, 12, 16), settings.milestones().subList(0, 7).stream()
            .map(FrontierSettings.Milestone::width).toList());
        assertEquals(59_999_968, settings.milestones().getLast().width());
    }

    @Test
    void difficultyRequirementsRoundUpAndSaturate() {
        var custom = new BigDecimal("1.25");
        assertEquals(List.of(25L, 50L, 100L, 200L, 400L, 800L, 1600L, 125L),
            java.util.Arrays.stream(Difficulty.values()).map(value -> value.requirement(100, custom)).toList());
        assertEquals(1, Difficulty.PEACEFUL.requirement(1, custom));
        assertEquals(Long.MAX_VALUE, Difficulty.LEGENDARY.requirement(Long.MAX_VALUE, custom));
    }

    @Test
    void worldSetupPreservesInstalledDifficultyLocks() throws IOException {
        var unlocked = defaults();
        var imported = unlocked.withWorldOptions(Difficulty.CUSTOM, new BigDecimal("1.25"),
            FrontierSettings.LockMode.UNLOCKED, 5, false);
        assertEquals(imported, unlocked.applyWorldSetup(imported));

        for (var lock : List.of(FrontierSettings.LockMode.SOFT, FrontierSettings.LockMode.PERMANENT)) {
            var installed = new FrontierSettings(unlocked.version(), Difficulty.HARD, BigDecimal.ONE, lock,
                1, 3, unlocked.animationTicks(), true, unlocked.milestones(), List.of());
            var result = installed.applyWorldSetup(imported);
            assertEquals(Difficulty.HARD, result.difficulty());
            assertEquals(BigDecimal.ONE, result.customMultiplier());
            assertEquals(lock, result.difficultyLock());
            assertEquals(3, result.startingWidth());
            assertEquals(3, result.maximumWidth());
            assertTrue(result.rewards().isEmpty());
            assertFalse(result.starterKit());
        }
    }

    @Test
    void dashboardFindsTheNextActualTerritoryExpansionAndNamedStage() throws IOException {
        var defaults = defaults();
        var settings = new FrontierSettings(defaults.version(), Difficulty.NORMAL, BigDecimal.ONE,
            FrontierSettings.LockMode.UNLOCKED, 7, 9, defaults.animationTicks(),
            defaults.starterKit(), defaults.milestones(), defaults.rewards());
        var world = start(settings);

        var initial = ProgressOverview.from(world);
        assertEquals(7, initial.width());
        assertEquals(9, initial.nextWidth());
        assertEquals(settings.requirement(settings.milestones().get(4)), initial.expansionXp());
        assertEquals("Survival", initial.nextStage());
        assertEquals(0.0, initial.expansionProgress());

        var player = UUID.randomUUID();
        world.award(player, initial.expansionXp());
        var capped = ProgressOverview.from(world);
        assertEquals(9, capped.width());
        assertEquals(0, capped.nextWidth());
        assertEquals("Survival", capped.nextStage());
        assertEquals(initial.expansionXp(), world.contribution(player));
    }

    @Test
    void awardExpandsAcrossMilestonesAndSpendingPreservesStage() throws IOException {
        var progress = start(defaults());
        assertEquals(1, progress.width());
        progress.award(null, 2);
        assertEquals(3, progress.width());
        progress.award(null, 118);
        assertEquals("survival", progress.stage().stage());
        assertTrue(progress.spend(100));
        assertFalse(progress.spend(21));
        assertEquals(120, progress.earnedXp());
        assertEquals(20, progress.spendableXp());
        assertEquals(16, progress.width());
    }

    @Test
    void directionalMilestonesUnlockOneEdgeAndRequireAFreshPreview() throws IOException {
        var settings = defaults().withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL);
        var world = WorldProgress.start(settings, new WorldProgress.Origin(0, 64, 0));
        var east = TerritoryBounds.Edge.EAST;
        assertEquals(new TerritoryBounds(0, 0, 1, 1), world.bounds());
        assertFalse(ProgressOverview.from(world).expansionReady());
        assertThrows(IllegalStateException.class, () -> world.expandedCopy(east, 1));
        world.award(null, 6);
        var available = ProgressOverview.from(world);
        assertTrue(available.expansionReady());
        assertEquals(3, available.nextWidth());
        var eastward = world.expandedCopy(east, 1);
        assertEquals(1, world.width());
        assertEquals(new TerritoryBounds(0, 0, 3, 1), eastward.bounds());
        assertEquals(6, eastward.spendableXp());
        assertThrows(IllegalStateException.class, () -> eastward.expandedCopy(east, 1));
        eastward.changeDifficulty(Difficulty.LEGENDARY, false);
        assertTrue(ProgressOverview.from(eastward).expansionReady());
        var northward = eastward.expandedCopy(TerritoryBounds.Edge.NORTH, 3);
        assertEquals(new TerritoryBounds(0, -2, 3, 1), northward.bounds());
        assertFalse(northward.bounds().contains(3, 0.5));
        assertFalse(northward.bounds().contains(0.5, 1));
        assertTrue(northward.bounds().contains(2.9, -1.9));
        assertFalse(ProgressOverview.from(northward).expansionReady());

        Path save = directory.resolve("directional.json");
        ProgressFiles.writeWorld(save, northward);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(northward.bounds(), restored.bounds());
        assertEquals(Difficulty.LEGENDARY, restored.settings().difficulty());
        assertEquals(5, restored.allocatedWidth());
    }

    @Test
    void directionalGrowthAtTheWorldLimitKeepsTheUnusedPartAvailable() throws IOException {
        var settings = defaults().withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL);
        int limit = TerritoryBounds.LIMIT;
        var world = WorldProgress.start(settings, new WorldProgress.Origin(limit - 2, 64, 0));
        world.award(null, 2);
        var eastward = world.expandedCopy(TerritoryBounds.Edge.EAST, 1);
        assertEquals(limit, eastward.bounds().maxX());
        assertTrue(ProgressOverview.from(eastward).expansionReady());
        assertThrows(IllegalStateException.class, () -> eastward.expandedCopy(TerritoryBounds.Edge.EAST, 2));
        var westward = eastward.expandedCopy(TerritoryBounds.Edge.WEST, 2);
        assertEquals(3, westward.width());
        assertFalse(ProgressOverview.from(westward).expansionReady());
    }

    @Test
    void classicSavesWithoutAnExpansionModeStillLoad() throws IOException {
        Path save = directory.resolve("classic.json");
        var world = start(defaults());
        world.award(null, 120);
        ProgressFiles.writeWorld(save, world);
        String current = Files.readString(save);
        String legacy = current.replaceFirst(",\\s*\"expansionMode\": \"CLASSIC\"", "");
        Files.writeString(save, legacy);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(FrontierSettings.ExpansionMode.CLASSIC, restored.settings().expansionMode());
        assertEquals(16, restored.width());
        assertEquals(16, restored.depth());
        Files.writeString(save, current.replace("\"CLASSIC\"", "\"DIRECITONAL\""));
        assertThrows(IOException.class, () -> ProgressFiles.readWorld(save));
    }

    @Test
    void shrinkingRequirementsCanAdvanceAndIncreasingThemNeverRevokesTerritory() throws IOException {
        var progress = start(defaults());
        progress.award(null, 200);
        progress.changeDifficulty(Difficulty.PEACEFUL, false);
        assertEquals(32, progress.width());
        progress.changeDifficulty(Difficulty.LEGENDARY, false);
        assertEquals("pioneer", progress.stage().stage());
        assertEquals(32, progress.width());
    }

    @Test
    void softAndPermanentLocksAreEnforcedInSharedProgression() throws IOException {
        var settings = defaults();
        var soft = start(lock(settings, FrontierSettings.LockMode.SOFT));
        assertThrows(IllegalStateException.class, () -> soft.changeDifficulty(Difficulty.CASUAL, false));
        soft.changeDifficulty(Difficulty.CASUAL, true);
        assertEquals(Difficulty.CASUAL, soft.settings().difficulty());
        var permanent = start(lock(settings, FrontierSettings.LockMode.PERMANENT));
        assertThrows(IllegalStateException.class, () -> permanent.changeDifficulty(Difficulty.CASUAL, true));
    }

    @Test
    void currenciesAndContributionsCannotOverflow() throws IOException {
        var progress = start(defaults());
        var player = UUID.randomUUID();
        progress.award(player, Long.MAX_VALUE - 5);
        assertEquals(5, progress.award(player, 10));
        assertEquals(Long.MAX_VALUE, progress.earnedXp());
        assertEquals(Long.MAX_VALUE, progress.spendableXp());
        assertEquals(Long.MAX_VALUE, progress.contributions().get(player));
        assertEquals("unbound", progress.stage().stage());
        assertEquals(0, progress.award(UUID.randomUUID(), 1));
    }

    @Test
    void saveRoundTripRetainsLocksClaimsContributionsAndBlockPositions() throws IOException {
        Path save = directory.resolve("data/frontierunbound/progression.json");
        var progress = start(lock(defaults(), FrontierSettings.LockMode.PERMANENT));
        var player = UUID.randomUUID();
        progress.award(player, 3200);
        progress.spend(250);
        assertTrue(progress.claim("example:story/first_flight"));
        assertTrue(progress.trackPlacement("minecraft:the_nether", -4503599627368550L));
        ProgressFiles.writeWorld(save, progress);
        var loaded = ProgressFiles.readWorld(save);
        assertEquals(progress.origin(), loaded.origin());
        assertEquals("settlement", loaded.stage().stage());
        assertEquals(2950, loaded.spendableXp());
        assertEquals(3200, loaded.contributions().get(player));
        assertEquals(FrontierSettings.LockMode.PERMANENT, loaded.settings().difficultyLock());
        assertFalse(loaded.claim("example:story/first_flight"));
        assertFalse(loaded.removePlacement("minecraft:overworld", -4503599627368550L));
        assertTrue(loaded.removePlacement("minecraft:the_nether", -4503599627368550L));
        ProgressFiles.writeWorld(save, loaded);
        assertFalse(ProgressFiles.readWorld(save).removePlacement("minecraft:the_nether", -4503599627368550L));
    }

    @Test
    void malformedSettingsAndFutureVersionSavesAreRejected() throws IOException {
        assertThrows(IOException.class, () -> ProgressFiles.readSettings(new StringReader("{\"version\": 1,}")));
        Path save = directory.resolve("progression.json");
        ProgressFiles.writeWorld(save, start(defaults()));
        Files.writeString(save, Files.readString(save).replaceFirst("\"version\": 1", "\"version\": 2"));
        assertThrows(IOException.class, () -> ProgressFiles.readWorld(save));
        assertTrue(Files.readString(save).contains("\"version\": 2"));
    }

    @Test
    void orderedRewardsSupportExactEntriesTagsNamespacesAndDimensions() throws IOException {
        var base = defaults();
        var settings = new FrontierSettings(1, Difficulty.NORMAL, BigDecimal.ONE, FrontierSettings.LockMode.UNLOCKED,
            1, base.maximumWidth(), 12, true, base.milestones(), List.of(
                new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "example:iron", "example:caves", 0),
                new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "#example:ores", null, 7),
                new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "example:*", null, 3),
                new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "*", null, 1)));
        var mine = FrontierSettings.Activity.MINE;
        assertEquals(0, settings.reward(mine, "example:iron", "example:caves", "example:ores"::equals));
        assertEquals(7, settings.reward(mine, "example:iron", "minecraft:overworld", "example:ores"::equals));
        assertEquals(3, settings.reward(mine, "example:shale", "minecraft:overworld", tag -> false));
        assertEquals(1, settings.reward(mine, "minecraft:stone", "minecraft:overworld", tag -> false));
    }

    private static WorldProgress start(FrontierSettings settings) {
        return WorldProgress.start(settings, new WorldProgress.Origin(3, 65, -7));
    }

    private static FrontierSettings lock(FrontierSettings settings, FrontierSettings.LockMode lock) {
        return new FrontierSettings(settings.version(), settings.difficulty(), settings.customMultiplier(),
            lock, settings.startingWidth(), settings.maximumWidth(), settings.animationTicks(),
            settings.starterKit(), settings.milestones(), settings.rewards());
    }

    private static FrontierSettings defaults() throws IOException {
        try (var reader = new InputStreamReader(
                 ProgressionTest.class.getResourceAsStream("/data/frontierunbound/default-settings.json"), StandardCharsets.UTF_8)) {
            return ProgressFiles.readSettings(reader);
        }
    }
}
