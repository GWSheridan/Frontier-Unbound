package io.github.gwsheridan.frontierunbound.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Rank;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProgressionTest {
    @TempDir Path directory;

    @Test
    void territoryPresetEditsPreserveOtherSettingsAndRoundTripBothModes() throws IOException {
        var original = defaults();
        var rules = new ChunkRules(4, 7, 3, ChunkRules.Adjacency.EDGE_OR_CORNER);
        var edited = original.withTerritoryOptions(FrontierSettings.ExpansionMode.CHUNK, 5, 13, 40, rules);
        var preset = directory.resolve("territory-settings.json");
        ProgressFiles.writeSettings(preset, edited);
        var restored = ProgressFiles.readSettings(preset);

        assertEquals(edited, restored);
        assertEquals(original, restored.withTerritoryOptions(original.expansionMode(), original.startingWidth(),
            original.maximumWidth(), original.animationTicks(), original.chunkRules()));
        var directional = restored.withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL);
        assertEquals(5, directional.startingWidth());
        assertEquals(13, directional.maximumWidth());
        assertEquals(40, directional.animationTicks());
        assertEquals(rules, directional.chunkRules());
        assertEquals(13, directional.previewProgression(Long.MAX_VALUE).milestoneWidth());
    }

    @Test
    void rewardPresetEditsPreservePriorityAndOtherSettingsAcrossExport() throws IOException {
        var original = defaults();
        var zero = new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "minecraft:stone", "minecraft:overworld", 0);
        var general = new FrontierSettings.RewardRule(FrontierSettings.Activity.MINE, "minecraft:*", null, 7);
        var edited = original.withRewards(List.of(zero, general));
        var export = directory.resolve("reward-rules.json");
        ProgressFiles.writeSettings(export, edited);
        var restored = ProgressFiles.readSettings(export);

        assertEquals(List.of(zero, general), restored.rewards());
        assertEquals(original, restored.withRewards(original.rewards()));
        assertEquals(0, restored.reward(FrontierSettings.Activity.MINE, "minecraft:stone", "minecraft:overworld", tag -> false));
        assertEquals(7, restored.reward(FrontierSettings.Activity.MINE, "minecraft:stone", "minecraft:the_nether", tag -> false));
        assertEquals(7, restored.withRewards(List.of(general, zero))
            .reward(FrontierSettings.Activity.MINE, "minecraft:stone", "minecraft:overworld", tag -> false));
    }

    @Test
    void progressionPreviewMatchesLiveMilestonesWhenRoundedThresholdsCoincide() throws IOException {
        var settings = defaults().withWorldOptions(Difficulty.CUSTOM, new BigDecimal("0.001"),
            FrontierSettings.LockMode.UNLOCKED, 4, true).withMilestones(List.of(
                new FrontierSettings.Milestone(0, 1, "origins", "Origins"),
                new FrontierSettings.Milestone(2, 3, null, null),
                new FrontierSettings.Milestone(6, 5, "ridge", "Ridge"),
                new FrontierSettings.Milestone(1_500, 7, "summit", "Summit")));
        var preview = settings.previewProgression(0);
        assertEquals(4, preview.milestoneWidth());
        assertTrue(preview.previousThreshold().isEmpty());
        assertEquals(1, preview.nextThreshold().orElseThrow());

        var progress = start(settings);
        progress.award(null, 1);
        preview = settings.previewProgression(1);
        assertEquals(progress.milestone() + 1, preview.milestonesReached());
        assertEquals(progress.stage().name(), preview.stage());
        assertEquals(progress.width(), preview.milestoneWidth());
        assertEquals(0, preview.previousThreshold().orElseThrow());
        assertEquals(2, preview.nextThreshold().orElseThrow());

        preview = settings.previewProgression(Long.MAX_VALUE);
        assertEquals("Summit", preview.stage());
        assertEquals(2, preview.previousThreshold().orElseThrow());
        assertTrue(preview.nextThreshold().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> settings.previewProgression(-1));
    }

    @Test
    void namedDifficultyUsesSavedThresholdsAndWorldLocksWithoutGrantingPresetMastery() throws IOException {
        String id = "frontier_example:trailblazer";
        var definition = ProgressFiles.readDatapackDifficulty(id, new StringReader("""
            {"name": "Trailblazer", "multiplier": 1.5}
            """));
        var initial = defaults().withDifficultyPresets(DifficultyPresets.EMPTY.withDefinitions(Map.of(id, definition)));
        var selected = initial.withDifficultyChoice(id);
        var settings = selected.withWorldOptions(selected.difficulty(), selected.customMultiplier(), FrontierSettings.LockMode.SOFT,
            selected.startingWidth(), selected.starterKit());
        assertEquals(Difficulty.CUSTOM, settings.difficulty());
        assertEquals(id, settings.difficultyChoice());
        assertEquals(BigDecimal.ONE, settings.customMultiplier());
        assertEquals(new BigDecimal("1.5"), settings.progressionMultiplier());
        assertEquals(3, settings.requirement(settings.milestones().get(1)));
        var expanded = start(settings);
        expanded.award(null, 2);
        assertEquals(1, expanded.width());
        expanded.award(null, 1);
        assertEquals(3, expanded.width());

        var file = directory.resolve("named-difficulty.json");
        ProgressFiles.writeWorld(file, expanded);
        var restored = ProgressFiles.readWorld(file);
        assertEquals(settings.difficultyPresets(), restored.settings().difficultyPresets());
        assertEquals("Trailblazer", ProgressOverview.from(restored).difficultyPresetName());
        assertThrows(IllegalStateException.class, () -> restored.changeDifficulty(Difficulty.LEGENDARY, false));
        restored.changeDifficulty(Difficulty.LEGENDARY, true);
        assertEquals(3, restored.width());
        restored.changeDifficulty(id, true);
        restored.award(null, Long.MAX_VALUE);
        assertTrue(restored.completed());
        assertNull(restored.masteredDifficulty());
    }

    @Test
    void invalidNamedDifficultyPresetsRejectBadFieldsAndUnresolvedSelections() throws IOException {
        String id = "frontier_example:trailblazer";
        for (String invalid : List.of("{\"multiplier\":1}", "{\"name\":\" \",\"multiplier\":1}",
            "{\"name\":\"Test\",\"multiplier\":\"1\"}", "{\"name\":\"Test\",\"multiplier\":0}",
            "{\"name\":\"Test\",\"multiplier\":1.1234567}", "{\"name\":\"Test\",\"multiplier\":1,\"extra\":0}",
            "{\"name\":\"Test\",\"multiplier\":1,\"multiplier\":2}")) {
            assertThrows(IOException.class, () -> ProgressFiles.readDatapackDifficulty(id, new StringReader(invalid)));
        }
        var unresolved = defaults().withDifficultyPresets(new DifficultyPresets(id, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> start(unresolved));
    }

    @Test
    void datapackAdvancementRewardRequiresAnEligibleIdAndExactRule() throws IOException {
        String id = "frontier_example:trail_kit";
        String valid = "{\"xp\":36,\"scope\":\"WORLD\"}";
        assertEquals(new AdvancementReward(36, AdvancementReward.Scope.WORLD),
            ProgressFiles.readDatapackAdvancementReward(id, new StringReader(valid)));
        assertEquals(new AdvancementReward(0, AdvancementReward.Scope.PLAYER),
            ProgressFiles.readDatapackAdvancementReward(id, new StringReader("{\"xp\":0,\"scope\":\"PLAYER\"}")));
        for (String invalid : List.of("{\"scope\":\"WORLD\"}", "{\"xp\":36}", "{\"xp\":1,\"xp\":2,\"scope\":\"PLAYER\"}",
            "{\"xp\":\"36\",\"scope\":\"WORLD\"}", "{\"xp\":0,\"scope\":\"TEAM\"}", "{\"xp\":0,\"scope\":\"WORLD\",\"extra\":1}",
            "{\"xp\":1000001,\"scope\":\"WORLD\"}", valid + valid)) {
            assertThrows(IOException.class, () -> ProgressFiles.readDatapackAdvancementReward(id, new StringReader(invalid)));
        }
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackAdvancementReward(
            "frontierunbound:progression/unbound", new StringReader(valid)));
    }

    @Test
    void datapackDimensionRulePreservesOptInAndUsesBothLinkedLedgers() throws IOException {
        var rule = ProgressFiles.readDatapackDimension(new StringReader("""
            {"mode":"LINKED","entryXp":24,"multiplier":1,
             "steps":[{"xp":0,"width":32},{"xp":18,"width":48,"overworldXp":100}],
             "rewards":[{"activity":"MINE","selector":"minecraft:nether_quartz_ore","xp":9}]}
            """));
        var base = defaults().withDifficulty(Difficulty.NORMAL);
        var merged = base.dimensions().withOverrides(Map.of(DimensionRules.NETHER, rule));
        assertFalse(merged.enabled());
        assertNull(merged.rule(DimensionRules.NETHER));
        assertEquals(base.dimensions().rules().get(DimensionRules.END), merged.rules().get(DimensionRules.END));

        var settings = base.withDimensions(merged.withEnabled(true));
        var world = start(settings);
        assertFalse(world.canEnter(DimensionRules.NETHER));
        world.award(null, 24);
        assertTrue(world.canEnter(DimensionRules.NETHER));
        assertTrue(world.enterDimension(DimensionRules.NETHER, new WorldProgress.Origin(3, 72, 4)));
        assertEquals(9, settings.reward(FrontierSettings.Activity.MINE, "minecraft:nether_quartz_ore",
            DimensionRules.NETHER, tag -> false));
        assertEquals(18, world.awardDimension(DimensionRules.NETHER, 18));
        assertEquals(24, world.earnedXp());
        assertEquals(32, world.dimension(DimensionRules.NETHER).bounds(rule).width());
        world.award(null, 76);
        assertEquals(48, world.dimension(DimensionRules.NETHER).bounds(rule).width());

        Path save = directory.resolve("datapack-dimension.json");
        ProgressFiles.writeWorld(save, world);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(rule, restored.settings().dimensions().rule(DimensionRules.NETHER));
        assertEquals(18, restored.dimension(DimensionRules.NETHER).earned());
        assertEquals(48, restored.dimension(DimensionRules.NETHER).bounds(rule).width());
    }

    @Test
    void invalidDatapackDimensionRulesFailBeforeTheyChangeSettings() throws IOException {
        String rule = """
            {"mode":"LINKED","entryXp":24,"multiplier":1,
             "steps":[{"xp":0,"width":32},{"xp":18,"width":48,"overworldXp":100}]}
            """;
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackDimension(
            new StringReader(rule.replace("\"entryXp\":24,", ""))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackDimension(
            new StringReader(rule.replace("\"xp\":0,", ""))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackDimension(
            new StringReader(rule.replace("LINKED", "INDEPENDENT"))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackDimension(
            new StringReader(rule.replace("\"width\":48", "\"width\":31"))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackDimension(
            new StringReader(rule.replace("overworldXp", "overworldXP"))));
        var small = ProgressFiles.readDatapackDimension(new StringReader(rule.replace("\"width\":32", "\"width\":15")));
        assertThrows(IllegalArgumentException.class, () -> DimensionRules.DISABLED.withOverrides(Map.of(DimensionRules.NETHER, small)));
        assertThrows(IllegalArgumentException.class, () -> DimensionRules.DISABLED.withOverrides(Map.of(DimensionRules.END, small)));
        assertThrows(IllegalArgumentException.class, () -> DimensionRules.DISABLED.withOverrides(Map.of(DimensionRules.OVERWORLD, small)));
    }

    @Test
    void customWorldChallengeDefinitionsAndCountersSurviveSaveAndCopies() throws IOException {
        String id = "frontier_example:calcite_collection";
        var definition = ProgressFiles.readDatapackChallenge(id, new StringReader("""
            {"name":"Calcite Collection","description":"Mine natural calcite.","trigger":"MINE_BLOCK",
             "entry":"minecraft:calcite","target":2,"xp":35}
            """));
        var settings = defaults().withAdditionalChallenges(List.of(definition))
            .withDifficulty(Difficulty.NORMAL).withExpansionMode(FrontierSettings.ExpansionMode.CLASSIC);
        assertEquals(settings, settings.withAdditionalChallenges(List.of(definition)));
        var world = start(settings);
        assertEquals(50, world.challenges().size());
        assertEquals(List.of(new CustomWorldChallenge.Status(definition, 0)), world.customChallenges());
        assertTrue(world.recordChallenge(WorldChallenge.CROPS));
        assertTrue(world.recordCustomChallenge(id));
        world = world.withHybridMode(true);
        assertEquals(1, world.challengeCount(WorldChallenge.CROPS));
        assertEquals(1, world.challengeCount(id));

        Path save = directory.resolve("custom-challenge.json");
        ProgressFiles.writeWorld(save, world);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(definition, restored.settings().customChallenges().getFirst());
        assertTrue(restored.recordCustomChallenge(id));
        assertFalse(restored.recordCustomChallenge(id));
        assertEquals(List.of(new CustomWorldChallenge.Status(definition, 2)), restored.customChallenges());
        assertThrows(IllegalArgumentException.class, () -> restored.recordCustomChallenge(WorldChallenge.CROPS.id()));
    }

    @Test
    void invalidCustomChallengesFailBeforeSettingsAreChanged() throws IOException {
        String id = "frontier_example:night_watch";
        String rule = """
            {"name":"Night Watch","description":"Defeat zombies.","trigger":"KILL_ENTITY",
             "entry":"minecraft:zombie","target":3,"xp":45}
            """;
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackChallenge(id,
            new StringReader(rule.replace("\"target\":3", "\"target\":0"))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackChallenge(id,
            new StringReader(rule.replace("\"xp\":45", "\"xp\":\"45\""))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackChallenge(id,
            new StringReader(rule.replace("minecraft:zombie", "#minecraft:zombie"))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackChallenge(id,
            new StringReader(rule.replace("KILL_ENTITY", "UNKNOWN_TRIGGER"))));
        var definition = ProgressFiles.readDatapackChallenge(id, new StringReader(rule));
        var conflict = ProgressFiles.readDatapackChallenge(id, new StringReader(rule.replace("45", "60")));
        assertThrows(IllegalArgumentException.class,
            () -> defaults().withAdditionalChallenges(List.of(definition, conflict)));
    }

    @Test
    void datapackUpgradeUsesTheNormalPurchaseRulesAndSurvivesSaveReload() throws IOException {
        String id = "frontier_example:quarry_charter";
        var upgrade = ProgressFiles.readDatapackUpgrade(id, new StringReader("""
            {"name":"Quarry Charter","branch":"MINING","tier":"ADVANCED","price":70,
             "effect":"MINING_BONUS","value":4,"requires":["deep_survey"]}
            """));
        var base = defaults().withDifficulty(Difficulty.NORMAL);
        var settings = base.withAdditionalUpgrades(List.of(upgrade));
        assertEquals(base.upgrades().size() + 1, settings.upgrades().size());
        assertEquals(settings, settings.withAdditionalUpgrades(List.of(upgrade)));
        var world = start(settings);
        world.award(null, 200);
        assertEquals(UpgradeDefinition.Status.PREREQUISITE, world.upgradeStatus(upgrade));
        assertThrows(IllegalStateException.class, () -> world.purchasedUpgradeCopy(id, 70, NexusTier.ADVANCED));
        var prepared = world.purchasedUpgradeCopy("prospectors_ledger", 20, NexusTier.BASIC)
            .purchasedUpgradeCopy("deep_survey", 45, NexusTier.REINFORCED);
        assertThrows(IllegalStateException.class, () -> prepared.purchasedUpgradeCopy(id, 70, NexusTier.REINFORCED));
        assertThrows(IllegalStateException.class, () -> prepared.purchasedUpgradeCopy(id, 69, NexusTier.ADVANCED));
        var purchased = prepared.purchasedUpgradeCopy(id, 70, NexusTier.ADVANCED);
        assertEquals(65, purchased.spendableXp());
        assertEquals(7, purchased.improvedReward(FrontierSettings.Activity.MINE, 3));
        assertThrows(IllegalStateException.class, () -> purchased.purchasedUpgradeCopy(id, 70, NexusTier.ADVANCED));

        Path save = directory.resolve("datapack-upgrades.json");
        ProgressFiles.writeWorld(save, purchased);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(upgrade, restored.upgrade(id));
        assertTrue(restored.ownsUpgrade(id));
        assertEquals(7, restored.improvedReward(FrontierSettings.Activity.MINE, 3));
    }

    @Test
    void invalidDatapackUpgradesFailBeforeChangingTheCatalogue() throws IOException {
        String id = "frontier_example:quarry_charter";
        String valid = """
            {"name":"Quarry Charter","branch":"MINING","tier":"ADVANCED","price":70,
             "effect":"MINING_BONUS","value":4,"requires":["deep_survey"]}
            """;
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackUpgrade(id,
            new StringReader(valid.replace("MINING_BONUS", "ADDON_ABILITY").replace("\"value\":4", "\"value\":1"))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackUpgrade(id,
            new StringReader(valid.replace("\"price\":70", "\"price\":\"70\""))));
        assertThrows(IOException.class, () -> ProgressFiles.readDatapackUpgrade(id,
            new StringReader(valid.replace("\"price\":70", "\"price\":70,\"price\":80"))));
        var base = defaults();
        var missing = ProgressFiles.readDatapackUpgrade(id, new StringReader(valid.replace("deep_survey", "missing")));
        assertThrows(IllegalArgumentException.class, () -> base.withAdditionalUpgrades(List.of(missing)));
        var circular = ProgressFiles.readDatapackUpgrade(id, new StringReader(valid.replace("deep_survey", id)));
        assertThrows(IllegalArgumentException.class, () -> base.withAdditionalUpgrades(List.of(circular)));
        var upgrade = ProgressFiles.readDatapackUpgrade(id, new StringReader(valid));
        var conflict = ProgressFiles.readDatapackUpgrade(id, new StringReader(valid.replace("70", "90")));
        assertThrows(IllegalArgumentException.class, () -> base.withAdditionalUpgrades(List.of(upgrade, conflict)));
    }

    @Test
    void datapackCampaignStagesCarryThroughActivationSaveAndPrestige() throws IOException {
        var stages = ProgressFiles.readCampaign(new StringReader("""
            [
              {"xp":0,"width":1,"stage":"trailhead","name":"Trailhead"},
              {"xp":4,"width":3},
              {"xp":24,"width":11,"stage":"waystation","name":"Waystation"},
              {"xp":96,"width":48,"stage":"high_frontier","name":"High Frontier"}
            ]
            """));
        var preset = defaults().withDifficulty(Difficulty.NORMAL);
        var settings = preset.withMilestones(stages);
        assertEquals(preset.rewards(), settings.rewards());
        assertEquals(preset.prestige(), settings.prestige());
        var world = start(settings);
        var player = UUID.randomUUID();
        assertEquals("Trailhead", world.stage().name());
        world.award(player, 4);
        assertEquals("Trailhead", world.stage().name());
        assertEquals(3, world.width());
        world.award(player, 20);
        assertEquals("Waystation", world.stage().name());
        assertEquals(11, world.width());
        assertEquals(PrestigeProgress.Status.NEEDS_UNBOUND, world.prestige(player).status());

        Path save = directory.resolve("campaign.json");
        ProgressFiles.writeWorld(save, world);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(stages, restored.settings().milestones());
        assertEquals("Waystation", restored.stage().name());
        restored.award(player, 72);
        assertEquals("High Frontier", restored.stage().name());
        assertEquals(48, restored.width());
        assertTrue(restored.completed());
        restored.award(player, 1);
        assertEquals(1, restored.prestige(player).earned());
    }

    @Test
    void invalidCampaignsFailBeforeSettingsAreApplied() {
        String first = "{\"xp\":0,\"width\":1,\"stage\":\"start\",\"name\":\"Start\"}";
        String last = "{\"xp\":10,\"width\":3,\"stage\":\"end\",\"name\":\"End\"}";
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader("[]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first.replace("\"xp\":0,", "") + "," + last + "]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + "," + last.replace("\"xp\":10", "\"xp\":\"10\"") + "]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + "," + last.replace("\"xp\":10", "\"xp\":0") + "]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + "," + last.replace("\"width\":3", "\"width\":1") + "]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + "," + last.replace("\"end\"", "\"start\"") + "]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + ",{\"xp\":10,\"width\":3}]")));
        assertThrows(IOException.class, () -> ProgressFiles.readCampaign(new StringReader(
            "[" + first + "," + last.replace("\"width\":3", "\"width\":3,\"width\":4") + "]")));
    }

    @Test
    void worldExplorerIsPersonalAndPreservesWorldStateAcrossClaimAndReload() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL).withExpansionMode(FrontierSettings.ExpansionMode.CHUNK));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        long finish = world.settings().requirement(world.settings().milestones().getLast());
        world.award(alex, finish - 1);
        world = world.claimedCopy(world.originChunk(), 2)
            .purchasedUpgradeCopy(SurveyUpgrade.ID, 12, NexusTier.BASIC).withHybridMode(true);
        Path save = directory.resolve("prestige.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("prestige");
        legacy.getAsJsonObject("settings").remove("prestige");
        Files.writeString(save, legacy.toString());
        var before = ProgressFiles.readWorld(save);
        assertEquals(PrestigeProgress.Status.NEEDS_UNBOUND, before.prestige(alex).status());
        assertThrows(IllegalStateException.class, () -> before.withWorldExplorer(alex));
        before.award(alex, 1);
        assertEquals(0, before.prestige(alex).earned());
        before.award(null, 10000);
        before.award(sam, 100);
        before.award(alex, 2500);
        assertEquals(PrestigeProgress.Status.READY, before.prestige(alex).status());
        assertEquals(PrestigeProgress.Status.COLLECTING, before.prestige(sam).status());
        var claimed = before.withWorldExplorer(alex);
        assertFalse(before.hasWorldExplorer(alex));
        assertThrows(IllegalStateException.class, () -> claimed.withWorldExplorer(alex));
        assertEquals(before.earnedXp(), claimed.earnedXp());
        assertEquals(before.spendableXp(), claimed.spendableXp());
        assertEquals(before.milestone(), claimed.milestone());
        assertEquals(before.chunkMap(), claimed.chunkMap());
        assertEquals(before.contribution(alex), claimed.contribution(alex));
        assertEquals(before.hybrid().view(alex), claimed.hybrid().view(alex));
        assertTrue(claimed.ownsUpgrade(SurveyUpgrade.ID));

        ProgressFiles.writeWorld(save, claimed.withHybridMode(false));
        var restored = ProgressFiles.readWorld(save);
        assertTrue(restored.hasWorldExplorer(alex));
        assertFalse(restored.hasWorldExplorer(sam));
        restored.award(alex, 12);
        assertEquals(2512, restored.prestige(alex).earned());
    }

    @Test
    void territoryMasterUsesSavedCumulativeFxPAndCannotBeClaimedOutOfOrderOrTwice() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 7499);
        world.award(sam, 7500);
        var explorer = world.withWorldExplorer(alex);
        Path save = directory.resolve("alpha61-prestige.json");
        ProgressFiles.writeWorld(save, explorer);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var legacyRules = legacy.getAsJsonObject("settings").getAsJsonObject("prestige");
        legacyRules.remove("territoryMasterXp");
        legacyRules.remove("frontierChampionXp");
        legacyRules.remove("realmConquerorXp");
        legacyRules.remove("worldArchitectXp");
        legacyRules.remove("ascendantXp");
        legacyRules.remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        assertEquals(Rank.WORLD_EXPLORER, restored.prestige(alex).earnedRank());
        assertEquals(Rank.TERRITORY_MASTER, restored.prestige(alex).rank());
        assertEquals(7499, restored.prestige(alex).earned());
        assertEquals(7500, restored.prestige(alex).required());
        assertEquals(PrestigeProgress.Status.COLLECTING, restored.prestige(alex).status());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.TERRITORY_MASTER));
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.TERRITORY_MASTER));
        assertEquals(Rank.WORLD_EXPLORER, restored.prestige(sam).rank());

        restored.award(null, 100);
        assertEquals(PrestigeProgress.Status.COLLECTING, restored.prestige(alex).status());
        restored.award(alex, 1);
        assertEquals(PrestigeProgress.Status.READY, restored.prestige(alex).status());
        assertThrows(IllegalStateException.class, () -> restored.withWorldExplorer(alex));
        var master = restored.withPrestigeClaim(alex, Rank.TERRITORY_MASTER);
        assertThrows(IllegalStateException.class, () -> master.withPrestigeClaim(alex, Rank.TERRITORY_MASTER));
        assertEquals(restored.earnedXp(), master.earnedXp());
        assertEquals(restored.spendableXp(), master.spendableXp());
        assertEquals(restored.bounds(), master.bounds());

        ProgressFiles.writeWorld(save, master);
        var saved = ProgressFiles.readWorld(save);
        assertTrue(saved.hasWorldExplorer(alex));
        assertTrue(saved.hasPrestigeRank(alex, Rank.TERRITORY_MASTER));
        assertFalse(saved.hasPrestigeRank(sam, Rank.TERRITORY_MASTER));
        assertEquals(Rank.TERRITORY_MASTER, saved.prestige(alex).earnedRank());
        assertEquals(Rank.FRONTIER_CHAMPION, saved.prestige(alex).rank());
        assertEquals(PrestigeProgress.Status.COLLECTING, saved.prestige(alex).status());
    }

    @Test
    void frontierChampionContinuesFromAnExistingTerritoryMasterSave() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 14999);
        world.award(sam, 15000);
        var master = world.withWorldExplorer(alex).withPrestigeClaim(alex, Rank.TERRITORY_MASTER)
            .withWorldExplorer(sam);
        Path save = directory.resolve("alpha62-prestige.json");
        ProgressFiles.writeWorld(save, master);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var legacyRules = legacy.getAsJsonObject("settings").getAsJsonObject("prestige");
        legacyRules.remove("frontierChampionXp");
        legacyRules.remove("realmConquerorXp");
        legacyRules.remove("worldArchitectXp");
        legacyRules.remove("ascendantXp");
        legacyRules.remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        var view = restored.prestige(alex);
        assertEquals(Rank.TERRITORY_MASTER, view.earnedRank());
        assertEquals(Rank.FRONTIER_CHAMPION, view.rank());
        assertEquals(14999, view.earned());
        assertEquals(15000, view.required());
        assertEquals(PrestigeProgress.Status.COLLECTING, view.status());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.FRONTIER_CHAMPION));
        restored.award(null, 500);
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION));
        restored.award(alex, 1);
        assertEquals(PrestigeProgress.Status.READY, restored.prestige(alex).status());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.TERRITORY_MASTER));

        var champion = restored.withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION);
        assertEquals(restored.spendableXp(), champion.spendableXp());
        assertEquals(restored.bounds(), champion.bounds());
        assertThrows(IllegalStateException.class, () -> champion.withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION));
        ProgressFiles.writeWorld(save, champion);
        var saved = ProgressFiles.readWorld(save);
        assertTrue(saved.hasWorldExplorer(alex));
        assertTrue(saved.hasPrestigeRank(alex, Rank.TERRITORY_MASTER));
        assertTrue(saved.hasPrestigeRank(alex, Rank.FRONTIER_CHAMPION));
        assertFalse(saved.hasPrestigeRank(sam, Rank.FRONTIER_CHAMPION));
        assertEquals(Rank.REALM_CONQUEROR, saved.prestige(alex).rank());
        assertEquals(PrestigeProgress.Status.COLLECTING, saved.prestige(alex).status());
    }

    @Test
    void realmConquerorContinuesFromAnExistingFrontierChampionSave() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 29999);
        world.award(sam, 30000);
        var champion = world.withWorldExplorer(alex).withPrestigeClaim(alex, Rank.TERRITORY_MASTER)
            .withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION)
            .withWorldExplorer(sam).withPrestigeClaim(sam, Rank.TERRITORY_MASTER);
        Path save = directory.resolve("alpha63-prestige.json");
        ProgressFiles.writeWorld(save, champion);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var legacyRules = legacy.getAsJsonObject("settings").getAsJsonObject("prestige");
        legacyRules.remove("realmConquerorXp");
        legacyRules.remove("worldArchitectXp");
        legacyRules.remove("ascendantXp");
        legacyRules.remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        var view = restored.prestige(alex);
        assertEquals(Rank.FRONTIER_CHAMPION, view.earnedRank());
        assertEquals(Rank.REALM_CONQUEROR, view.rank());
        assertEquals(29999, view.earned());
        assertEquals(30000, view.required());
        assertEquals(PrestigeProgress.Status.COLLECTING, view.status());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.REALM_CONQUEROR));
        restored.award(null, 500);
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.REALM_CONQUEROR));
        restored.award(alex, 1);
        assertEquals(PrestigeProgress.Status.READY, restored.prestige(alex).status());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION));

        var conqueror = restored.withPrestigeClaim(alex, Rank.REALM_CONQUEROR);
        assertEquals(restored.spendableXp(), conqueror.spendableXp());
        assertEquals(restored.bounds(), conqueror.bounds());
        assertThrows(IllegalStateException.class, () -> conqueror.withPrestigeClaim(alex, Rank.REALM_CONQUEROR));
        ProgressFiles.writeWorld(save, conqueror);
        var saved = ProgressFiles.readWorld(save);
        assertTrue(saved.hasWorldExplorer(alex));
        assertTrue(saved.hasPrestigeRank(alex, Rank.TERRITORY_MASTER));
        assertTrue(saved.hasPrestigeRank(alex, Rank.FRONTIER_CHAMPION));
        assertTrue(saved.hasPrestigeRank(alex, Rank.REALM_CONQUEROR));
        assertFalse(saved.hasPrestigeRank(sam, Rank.REALM_CONQUEROR));
        assertEquals(Rank.WORLD_ARCHITECT, saved.prestige(alex).rank());
        assertEquals(PrestigeProgress.Status.COLLECTING, saved.prestige(alex).status());
    }

    @Test
    void worldArchitectUsesPriorPrestigeFxPAndRequiresRealmConqueror() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 49999);
        world.award(sam, 50000);
        var conqueror = world.withWorldExplorer(alex).withPrestigeClaim(alex, Rank.TERRITORY_MASTER)
            .withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION).withPrestigeClaim(alex, Rank.REALM_CONQUEROR);
        Path save = directory.resolve("alpha64-prestige.json");
        ProgressFiles.writeWorld(save, conqueror);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var legacyRules = legacy.getAsJsonObject("settings").getAsJsonObject("prestige");
        legacyRules.remove("worldArchitectXp");
        legacyRules.remove("ascendantXp");
        legacyRules.remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        assertEquals(new PrestigeProgress.View(Rank.WORLD_ARCHITECT, PrestigeProgress.Status.COLLECTING, 49999, 50000),
            restored.prestige(alex));
        assertEquals(Rank.REALM_CONQUEROR, restored.prestige(alex).earnedRank());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.WORLD_ARCHITECT));
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.WORLD_ARCHITECT));
        restored.award(alex, 1);
        var architect = restored.withPrestigeClaim(alex, Rank.WORLD_ARCHITECT);
        assertEquals(restored.spendableXp(), architect.spendableXp());
        assertEquals(restored.bounds(), architect.bounds());
        assertThrows(IllegalStateException.class, () -> architect.withPrestigeClaim(alex, Rank.WORLD_ARCHITECT));
        ProgressFiles.writeWorld(save, architect);
        var saved = ProgressFiles.readWorld(save);
        assertTrue(saved.hasPrestigeRank(alex, Rank.REALM_CONQUEROR));
        assertTrue(saved.hasPrestigeRank(alex, Rank.WORLD_ARCHITECT));
        assertFalse(saved.hasPrestigeRank(sam, Rank.WORLD_ARCHITECT));
        assertEquals(Rank.ASCENDANT, saved.prestige(alex).rank());
        assertEquals(PrestigeProgress.Status.COLLECTING, saved.prestige(alex).status());
    }

    @Test
    void ascendantContinuesFromAnExistingWorldArchitectSave() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 74999);
        world.award(sam, 75000);
        var architect = world.withWorldExplorer(alex).withPrestigeClaim(alex, Rank.TERRITORY_MASTER)
            .withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION).withPrestigeClaim(alex, Rank.REALM_CONQUEROR)
            .withPrestigeClaim(alex, Rank.WORLD_ARCHITECT);
        Path save = directory.resolve("alpha65-prestige.json");
        ProgressFiles.writeWorld(save, architect);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var legacyRules = legacy.getAsJsonObject("settings").getAsJsonObject("prestige");
        legacyRules.remove("ascendantXp");
        legacyRules.remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        assertEquals(new PrestigeProgress.View(Rank.ASCENDANT, PrestigeProgress.Status.COLLECTING, 74999, 75000),
            restored.prestige(alex));
        assertEquals(Rank.WORLD_ARCHITECT, restored.prestige(alex).earnedRank());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.ASCENDANT));
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.ASCENDANT));
        restored.award(alex, 1);
        var ascendant = restored.withPrestigeClaim(alex, Rank.ASCENDANT);
        assertEquals(restored.spendableXp(), ascendant.spendableXp());
        assertEquals(restored.bounds(), ascendant.bounds());
        assertThrows(IllegalStateException.class, () -> ascendant.withPrestigeClaim(alex, Rank.ASCENDANT));
        ProgressFiles.writeWorld(save, ascendant);
        var saved = ProgressFiles.readWorld(save);
        assertTrue(saved.hasPrestigeRank(alex, Rank.WORLD_ARCHITECT));
        assertTrue(saved.hasPrestigeRank(alex, Rank.ASCENDANT));
        assertFalse(saved.hasPrestigeRank(sam, Rank.ASCENDANT));
        assertEquals(Rank.ETERNAL_PIONEER, saved.prestige(alex).rank());
        assertEquals(PrestigeProgress.Status.COLLECTING, saved.prestige(alex).status());
    }

    @Test
    void eternalPioneerFinishesTheLadderAndPreservesTheFullRankHistory() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(null, world.settings().requirement(world.settings().milestones().getLast()));
        world.award(alex, 99999);
        world.award(sam, 100000);
        var ascendant = world.withWorldExplorer(alex).withPrestigeClaim(alex, Rank.TERRITORY_MASTER)
            .withPrestigeClaim(alex, Rank.FRONTIER_CHAMPION).withPrestigeClaim(alex, Rank.REALM_CONQUEROR)
            .withPrestigeClaim(alex, Rank.WORLD_ARCHITECT).withPrestigeClaim(alex, Rank.ASCENDANT);
        Path save = directory.resolve("alpha66-prestige.json");
        ProgressFiles.writeWorld(save, ascendant);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.getAsJsonObject("settings").getAsJsonObject("prestige").remove("eternalPioneerXp");
        Files.writeString(save, legacy.toString());

        var restored = ProgressFiles.readWorld(save);
        assertEquals(new PrestigeProgress.View(Rank.ETERNAL_PIONEER, PrestigeProgress.Status.COLLECTING, 99999, 100000),
            restored.prestige(alex));
        assertEquals(Rank.ASCENDANT, restored.prestige(alex).earnedRank());
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(sam, Rank.ETERNAL_PIONEER));
        assertThrows(IllegalStateException.class, () -> restored.withPrestigeClaim(alex, Rank.ETERNAL_PIONEER));
        restored.award(alex, 1);
        var pioneer = restored.withPrestigeClaim(alex, Rank.ETERNAL_PIONEER);
        assertEquals(restored.spendableXp(), pioneer.spendableXp());
        assertEquals(restored.bounds(), pioneer.bounds());
        assertThrows(IllegalStateException.class, () -> pioneer.withPrestigeClaim(alex, Rank.ETERNAL_PIONEER));
        pioneer.award(alex, 1);
        ProgressFiles.writeWorld(save, pioneer);
        var saved = ProgressFiles.readWorld(save);
        assertEquals(7, Rank.values().length);
        for (Rank rank : Rank.values()) {
            assertTrue(saved.hasPrestigeRank(alex, rank));
            assertFalse(saved.hasPrestigeRank(sam, rank));
        }
        assertEquals(Rank.ETERNAL_PIONEER, saved.prestige(alex).earnedRank());
        assertEquals(new PrestigeProgress.View(Rank.ETERNAL_PIONEER, PrestigeProgress.Status.CLAIMED, 100001, 100000),
            saved.prestige(alex));
    }

    @Test
    void prestigeRequirementsLoadFromPresetsAndSurviveSettingsCopies() throws IOException {
        Path preset = directory.resolve("prestige-settings.json");
        ProgressFiles.writeSettings(preset, defaults());
        var json = com.google.gson.JsonParser.parseString(Files.readString(preset)).getAsJsonObject();
        json.add("prestige", com.google.gson.JsonParser.parseString(
            """
            {"worldExplorerXp":0,"territoryMasterXp":1,"frontierChampionXp":10,
             "realmConquerorXp":20,"worldArchitectXp":30,"ascendantXp":50,"eternalPioneerXp":100}
            """));
        Files.writeString(preset, json.toString());
        var settings = ProgressFiles.readSettings(preset).withDifficulty(Difficulty.NORMAL)
            .withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL);
        var id = UUID.randomUUID();
        var world = start(settings);
        assertEquals(PrestigeProgress.Status.NEEDS_UNBOUND, world.prestige(id).status());
        world.award(null, settings.requirement(settings.milestones().getLast()));
        assertEquals(PrestigeProgress.Status.READY, world.prestige(id).status());
        var explorer = world.withWorldExplorer(id);
        assertTrue(explorer.hasWorldExplorer(id));
        assertEquals(1, explorer.prestige(id).required());
        assertEquals(PrestigeProgress.Status.COLLECTING, explorer.prestige(id).status());
        explorer.award(id, 1);
        assertEquals(PrestigeProgress.Status.READY, explorer.prestige(id).status());
        var master = explorer.withPrestigeClaim(id, Rank.TERRITORY_MASTER);
        assertEquals(10, master.prestige(id).required());
        assertEquals(PrestigeProgress.Status.COLLECTING, master.prestige(id).status());
        master.award(id, 9);
        var champion = master.withPrestigeClaim(id, Rank.FRONTIER_CHAMPION);
        assertEquals(20, champion.prestige(id).required());
        champion.award(id, 10);
        var conqueror = champion.withPrestigeClaim(id, Rank.REALM_CONQUEROR);
        assertEquals(30, conqueror.prestige(id).required());
        conqueror.award(id, 10);
        var architect = conqueror.withPrestigeClaim(id, Rank.WORLD_ARCHITECT);
        assertEquals(50, architect.prestige(id).required());
        architect.award(id, 20);
        assertEquals(100, architect.withPrestigeClaim(id, Rank.ASCENDANT).prestige(id).required());
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, -1L));
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, 0L, -1L));
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, 0L, 0L, -1L));
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, 0L, 0L, 0L, -1L));
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, 0L, 0L, 0L, 0L, -1L));
        assertThrows(IllegalArgumentException.class, () -> new PrestigeRules(true, 0L, 0L, 0L, 0L, 0L, 0L, -1L));
        json.add("prestige", com.google.gson.JsonParser.parseString("{\"enabled\":false}"));
        Files.writeString(preset, json.toString());
        var disabled = start(ProgressFiles.readSettings(preset));
        disabled.award(id, 310000);
        assertEquals(PrestigeProgress.Status.DISABLED, disabled.prestige(id).status());
        assertEquals(2500, disabled.prestige(id).required());
        assertThrows(IllegalStateException.class, () -> disabled.withWorldExplorer(id));
    }

    @Test
    void hybridSharesWorldGrowthAndSavesOnlyTheClaimingPlayersRewards() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(alex, 120);
        world = world.withCompetition(CompetitiveProgress.Format.PLAYERS);
        world.award(sam, 32);
        Path save = directory.resolve("hybrid.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("hybrid");
        Files.writeString(save, legacy.toString());
        world = ProgressFiles.readWorld(save);
        assertFalse(world.hybrid().enabled());
        world = world.withHybridMode(true);
        assertFalse(world.restrictedReach());
        assertFalse(world.competitive().enabled());
        assertEquals(0, world.hybrid().view(alex).earned());

        world.award(alex, 250);
        world.award(sam, 40);
        world.award(null, 100);
        assertEquals(542, world.earnedXp());
        assertEquals(22, world.width());
        assertEquals(370, world.contribution(alex));
        assertEquals(72, world.contribution(sam));
        assertEquals(250, world.hybrid().view(alex).earned());
        assertEquals(40, world.hybrid().view(sam).earned());
        var before = world;
        var footing = HybridProgress.Reward.SURE_FOOTING;
        var grit = HybridProgress.Reward.FRONTIER_GRIT;
        assertThrows(IllegalStateException.class, () -> before.withHybridReward(sam, footing));
        world = world.withHybridReward(alex, footing).withHybridReward(alex, grit);
        assertFalse(before.hybrid().activeReward(alex, footing));
        assertFalse(world.hybrid().activeReward(sam, footing));
        assertEquals(before.spendableXp(), world.spendableXp());
        assertEquals(before.earnedXp(), world.earnedXp());
        assertEquals(250, world.hybrid().view(alex).earned());
        var claimed = world;
        assertThrows(IllegalStateException.class, () -> claimed.withHybridReward(alex, footing));

        world = world.withIndividualMode(true);
        assertFalse(world.hybrid().activeReward(alex, footing));
        world.award(alex, 35);
        world = world.withHybridMode(true);
        ProgressFiles.writeWorld(save, world);
        var loaded = ProgressFiles.readWorld(save);
        assertEquals(250, loaded.hybrid().view(alex).earned());
        assertTrue(loaded.hybrid().activeReward(alex, footing));
        assertTrue(loaded.hybrid().activeReward(alex, grit));
        assertFalse(loaded.hybrid().activeReward(alex, HybridProgress.Reward.TRAIL_ENDURANCE));
        assertEquals(40, loaded.hybrid().view(sam).earned());
        assertEquals(405, loaded.contribution(alex));
        var resumedRace = loaded.withCompetition(CompetitiveProgress.Format.PLAYERS);
        assertFalse(resumedRace.hybrid().enabled());
        assertEquals(32, resumedRace.competitive().view(sam, resumedRace).earned());
        var resumedIndividual = resumedRace.withIndividualMode(true);
        assertEquals(35, resumedIndividual.individual().view(alex, resumedIndividual.settings()).earned());
    }

    @Test
    void raceFormatsSaveSeparateTerritoryRanksAndTeamCreditStaysWithItsEntrant() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        var finn = UUID.randomUUID();
        world = world.withIndividualMode(true);
        world.award(alex, 800);
        Path save = directory.resolve("competition.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("competitive");
        Files.writeString(save, legacy.toString());
        world = ProgressFiles.readWorld(save).withCompetition(CompetitiveProgress.Format.PLAYERS);
        assertFalse(world.individual().enabled());
        assertEquals(0, world.competitive().view(alex, world).earned());
        world.competitive().recordPlayer(alex, "Alex", true);
        world.competitive().recordPlayer(sam, "Sam", true);
        world.competitive().recordPlayer(finn, "Finn", true);
        world.award(alex, 120);
        world.award(sam, 200);
        world.award(finn, 32);
        world.award(null, 1000);
        assertEquals(List.of(1, 1, 3), world.competitive().leaders(world).stream()
            .map(CompetitiveProgress.Standing::rank).toList());
        assertEquals(256, world.competitive().view(sam, world).area());

        world = world.withCompetition(CompetitiveProgress.Format.TEAMS);
        var teams = world.teams().copy();
        teams.create(alex, "Alex", "rangers");
        teams.create(sam, "Sam", "scouts");
        world = world.withTeams(teams);
        assertFalse(world.teams().enabled());
        world.award(alex, 120);
        world.award(sam, 32);
        world.award(finn, 200);
        assertEquals(0, world.competitive().view(finn, world).earned());
        teams = world.teams().copy();
        teams.invite(alex, finn);
        teams.accept(finn, "Finn", "rangers");
        world = world.withTeams(teams);
        world.award(finn, 200);
        assertEquals(320, world.competitive().view(alex, world).earned());
        assertEquals(484, world.competitive().view(finn, world).area());
        assertEquals(0, world.teams().team("rangers").earned());
        teams = world.teams().copy();
        teams.kick(alex, "Finn");
        world = world.withTeams(teams);
        assertEquals(320, world.competitive().view(alex, world).earned());
        assertEquals(1, world.playerReach(finn));

        ProgressFiles.writeWorld(save, world);
        world = ProgressFiles.readWorld(save);
        assertEquals(CompetitiveProgress.Format.TEAMS, world.competitive().format());
        assertEquals("rangers", world.competitive().leaders(world).getFirst().name());
        world = world.withCompetition(CompetitiveProgress.Format.PLAYERS);
        assertEquals(120, world.competitive().view(alex, world).earned());
        world = world.withIndividualMode(true);
        assertFalse(world.competitive().enabled());
        assertEquals(800, world.individual().view(alex, world.settings()).earned());
    }

    @Test
    void raceScoreCountsOnlyReachThatOverlapsUnlockedWorldLand() throws IOException {
        var player = UUID.randomUUID();
        var settings = defaults().withDifficulty(Difficulty.NORMAL);
        var classic = start(settings).withCompetition(CompetitiveProgress.Format.PLAYERS);
        classic.award(player, 120);
        assertEquals(225, classic.competitive().view(player, classic).area());
        classic.award(null, 1000);
        assertEquals(256, classic.competitive().view(player, classic).area());

        var directional = start(settings.withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL))
            .withCompetition(CompetitiveProgress.Format.PLAYERS);
        directional.award(player, 120);
        assertEquals(16, directional.playerReach(player));
        assertEquals(1, directional.competitive().view(player, directional).area());
        directional = directional.expandedCopy(TerritoryBounds.Edge.EAST, 1);
        assertEquals(3, directional.competitive().view(player, directional).area());

        var chunks = start(settings.withExpansionMode(FrontierSettings.ExpansionMode.CHUNK))
            .withCompetition(CompetitiveProgress.Format.PLAYERS);
        chunks.award(player, 120);
        assertEquals(1, chunks.competitive().view(player, chunks).area());
        chunks = chunks.claimedCopy(chunks.originChunk(), 2);
        assertEquals(168, chunks.competitive().view(player, chunks).area());
        var origin = chunks.originChunk();
        chunks = chunks.claimedCopy(new ChunkCell(origin.x() - 1, origin.z()), 6);
        assertEquals(224, chunks.competitive().leaders(chunks).getFirst().area());
    }

    @Test
    void personalReachUsesOnlyNewPlayerXpAndSurvivesModeChangesAndReload() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.NORMAL).withExpansionMode(FrontierSettings.ExpansionMode.CHUNK));
        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        world.award(alex, 800);
        var teams = world.teams().withMode(true);
        teams.create(alex, "Alex", "pioneers");
        world = world.withTeams(teams);
        world.award(alex, 32);

        Path save = directory.resolve("individual.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("individual");
        Files.writeString(save, legacy.toString());
        world = ProgressFiles.readWorld(save).withIndividualMode(true);
        assertFalse(world.teams().enabled());
        assertEquals(0, world.individual().view(alex, world.settings()).earned());
        assertEquals(world.settings().startingWidth(), world.playerReach(alex));

        world.award(alex, 120);
        world.award(sam, 2);
        world.award(null, 8800);
        assertEquals(16, world.playerReach(alex));
        assertEquals(3, world.playerReach(sam));
        assertEquals(22, world.individual().view(alex, world.settings()).nextReach());
        assertEquals(320, world.individual().view(alex, world.settings()).nextXp());
        assertEquals(952, world.contribution(alex));
        assertEquals(9754, world.earnedXp());

        world = world.withTeams(world.teams().withMode(true));
        assertNull(world.individual().view(alex, world.settings()));
        world.award(alex, 32);
        world = world.withIndividualMode(true);
        assertEquals(64, world.teams().team("pioneers").earned());
        world.changeDifficulty(Difficulty.HARD, true);
        assertEquals(16, world.playerReach(alex));
        var stored = world.claimedCopy(world.originChunk(), 2).purchasedUpgradeCopy(SurveyUpgrade.ID, 12, NexusTier.BASIC);
        ProgressFiles.writeWorld(save, stored);

        var loaded = ProgressFiles.readWorld(save);
        assertTrue(loaded.individual().enabled());
        assertTrue(loaded.ownsUpgrade(SurveyUpgrade.ID));
        assertEquals(120, loaded.individual().view(alex, loaded.settings()).earned());
        assertEquals(640, loaded.individual().view(alex, loaded.settings()).nextXp());
        assertEquals(3, loaded.playerReach(sam));
    }

    @Test
    void twoTeamsEarnAndKeepTheirOwnTerritoryAcrossMembershipChangesAndReload() throws IOException {
        var world = start(defaults());
        Path save = directory.resolve("teams.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("teams");
        Files.writeString(save, legacy.toString());
        world = ProgressFiles.readWorld(save);
        assertFalse(world.teams().enabled());

        var alex = UUID.randomUUID();
        var sam = UUID.randomUUID();
        var guest = UUID.randomUUID();
        var teams = world.teams().withMode(true);
        assertEquals("pioneers", teams.create(alex, "Alex", "Pioneers"));
        teams.create(sam, "Sam", "scouts");
        world = world.withTeams(teams);
        int startingWidth = world.settings().startingWidth();
        var settings = world.settings();
        long firstGrowth = settings.milestones().stream().filter(step -> settings.width(step) > startingWidth)
            .mapToLong(settings::requirement).findFirst().orElseThrow();
        assertEquals(firstGrowth, world.award(alex, firstGrowth));
        world.award(sam, 1);
        world.award(guest, 10);
        world.award(null, 20);
        assertTrue(world.teams().reach(alex, settings) > startingWidth);
        assertEquals(startingWidth, world.teams().reach(guest, settings));
        assertEquals(firstGrowth, world.teams().team("pioneers").earned());
        assertEquals(firstGrowth + 31, world.earnedXp());

        teams = world.teams().copy();
        teams.leave(sam);
        teams.invite(alex, sam);
        world = world.withTeams(teams);
        ProgressFiles.writeWorld(save, world);
        world = ProgressFiles.readWorld(save);
        assertEquals(List.of("pioneers", "scouts"), world.teams().view(sam, world.settings()).invites());
        var roster = world.teams().copy();
        assertThrows(IllegalStateException.class, () -> roster.accept(guest, "Guest", "pioneers"));
        roster.accept(sam, "Sam", "pioneers");
        assertThrows(IllegalStateException.class, () -> roster.leave(alex));
        roster.transfer(alex, "Sam");
        roster.kick(sam, alex.toString());
        world = world.withTeams(roster);
        world.award(sam, 7);
        assertEquals(1, world.teams().team("scouts").earned());
        assertEquals(7, world.teams().view(sam, world.settings()).contribution());
        assertEquals(firstGrowth + 7, world.teams().team("pioneers").earned());
        assertEquals(startingWidth, world.teams().reach(alex, world.settings()));

        world = world.withTeams(world.teams().withMode(false));
        world.award(sam, 11);
        assertNull(world.teams().view(sam, world.settings()));
        world = world.withTeams(world.teams().withMode(true));
        int reach = world.teams().reach(sam, world.settings());
        world.changeDifficulty(Difficulty.HARD, true);
        assertTrue(world.teams().reach(sam, world.settings()) >= reach);
        assertEquals(firstGrowth + 7, world.teams().view(sam, world.settings()).earned());
        assertEquals(19, world.contribution(sam));
        assertEquals("pioneers", world.teams().leaderboard(world.settings()).getFirst().id());
    }

    @Test
    void addonUpgradeOwnershipAndRequirementsSurviveWithoutAProvider() throws IOException {
        var progress = start(defaults());
        var first = new UpgradeDefinition("demo_mod:tools/survey", "Survey Kit", UpgradeDefinition.Branch.EXPLORATION,
            NexusTier.BASIC, 25, UpgradeDefinition.Effect.ADDON_ABILITY, 1, List.of());
        var second = new UpgradeDefinition("demo_mod:tools/traverse", "Traverse Kit", UpgradeDefinition.Branch.EXPLORATION,
            NexusTier.REINFORCED, 35, UpgradeDefinition.Effect.ADDON_ABILITY, 1, List.of(first.id()));
        progress.appendUpgradeDefinitions(List.of(first, second));
        progress.award(null, 100);
        assertEquals(UpgradeDefinition.Status.PREREQUISITE, progress.upgradeStatus(second));
        progress = progress.purchasedUpgradeCopy(first.id(), 25, NexusTier.BASIC);
        Path save = directory.resolve("addon-world.json");
        ProgressFiles.writeWorld(save, progress);

        var loaded = ProgressFiles.readWorld(save);
        assertTrue(loaded.ownsUpgrade(first.id()));
        assertEquals(second, loaded.upgrade(second.id()));
        assertEquals(75, loaded.spendableXp());
        assertThrows(IllegalStateException.class, () -> loaded.purchasedUpgradeCopy(second.id(), 35, NexusTier.BASIC));
    }

    @Test
    void sharedChallengeCountsSurviveLegacyUpgradeWorldCopiesAndReloads() throws IOException {
        var world = start(defaults().withExpansionMode(FrontierSettings.ExpansionMode.CHUNK));
        Path save = directory.resolve("challenge-progress.json");
        ProgressFiles.writeWorld(save, world);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.remove("challengeCounts");
        legacy.getAsJsonObject("settings").remove("worldChallenges");
        Files.writeString(save, legacy.toString());

        world = ProgressFiles.readWorld(save);
        assertEquals(50, world.challenges().size());
        assertTrue(world.recordChallenge(WorldChallenge.ORES));
        assertTrue(world.recordChallengeBiome("minecraft:plains"));
        world.award(null, 20);
        var upgraded = world.claimedCopy(world.originChunk(), 2).purchasedUpgradeCopy(SurveyUpgrade.ID, 12, NexusTier.BASIC);
        ProgressFiles.writeWorld(save, upgraded);

        var loaded = ProgressFiles.readWorld(save);
        assertEquals(1, loaded.challengeCount(WorldChallenge.ORES));
        assertFalse(loaded.recordChallengeBiome("minecraft:plains"));
        assertTrue(loaded.recordChallengeBiome("minecraft:savanna"));
        assertEquals(2, loaded.challengeCount(WorldChallenge.BIOMES));
    }

    @Test
    void challengeTuningKeepsDefaultsAndCapsTheSharedCount() throws IOException {
        Path preset = directory.resolve("challenge-settings.json");
        ProgressFiles.writeSettings(preset, defaults());
        var json = com.google.gson.JsonParser.parseString(Files.readString(preset)).getAsJsonObject();
        json.add("worldChallenges", com.google.gson.JsonParser.parseString(
            """
            {"miners_fortune":{"target":2,"xp":10},"bountiful_harvest":{"target":0,"xp":0}}
            """));
        Files.writeString(preset, json.toString());
        var world = start(ProgressFiles.readSettings(preset).withDifficulty(Difficulty.HARD));
        assertEquals(49, world.challenges().size());
        assertEquals(8, WorldChallenge.BREEDING.rule(world.settings()).target());
        assertEquals(10, WorldChallenge.ORES.rule(world.settings()).xp());
        assertFalse(world.recordChallenge(WorldChallenge.CROPS));
        assertTrue(world.recordChallenge(WorldChallenge.ORES));
        assertTrue(world.recordChallenge(WorldChallenge.ORES));
        assertFalse(world.recordChallenge(WorldChallenge.ORES));
        assertTrue(world.challenges().getFirst().complete());
    }

    @Test
    void guardianScalesAndPaysTheFirstVictoryOnlyAcrossReloads() throws IOException {
        var normal = defaults().withDifficulty(Difficulty.NORMAL);
        assertEquals(new GuardianBalance(108, 8), GuardianBalance.plan(normal, 0, 1));
        assertEquals(new GuardianBalance(164, 8), GuardianBalance.plan(normal, 8, 3));
        var legendary = normal.withDifficulty(Difficulty.LEGENDARY);
        assertEquals(new GuardianBalance(356, 12), GuardianBalance.plan(legendary, 100, 20));

        var world = start(normal);
        long before = world.earnedXp();
        assertEquals(750, world.completeGuardian());
        assertEquals(0, world.completeGuardian());
        Path save = directory.resolve("guardian-victory.json");
        ProgressFiles.writeWorld(save, world);
        var loaded = ProgressFiles.readWorld(save);
        assertEquals(before + 750, loaded.earnedXp());
        assertEquals(0, loaded.completeGuardian());
        assertEquals(50, loaded.challenges().size());
    }

    @Test
    void siegeWavesScaleWithDifficultyProgressAndGroupSize() throws IOException {
        var normal = defaults().withDifficulty(Difficulty.NORMAL);
        var solo = SiegeRules.plan(normal, 0, 1);
        assertEquals(3, solo.waves());
        assertEquals(4, solo.mobs(1));
        assertEquals(6, solo.mobs(3));
        assertEquals(8, SiegeRules.plan(normal, 0, 3).mobs(1));
        assertEquals(6, SiegeRules.plan(normal, 16, 1).mobs(1));
        var legendary = SiegeRules.plan(normal.withDifficulty(Difficulty.LEGENDARY), 32, 100);
        assertEquals(4, legendary.waves());
        assertEquals(24, legendary.mobs(4));
    }

    @Test
    void siegeDefaultsProtectBasesAndVictoryCooldownPersistsWithRewards() throws IOException {
        Path save = directory.resolve("siege.json");
        var progress = start(defaults());
        ProgressFiles.writeWorld(save, progress);
        var legacy = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        legacy.getAsJsonObject("settings").remove("siege");
        legacy.remove("siegeReadyAt");
        Files.writeString(save, legacy.toString());
        progress = ProgressFiles.readWorld(save);
        var rules = progress.settings().siege();
        assertEquals(SiegeRules.DEFAULT, rules);
        assertFalse(rules.allowBaseDamage());
        assertEquals(0, progress.siegeReadyAt());
        assertEquals(150, progress.completeSiege(800, rules));
        ProgressFiles.writeWorld(save, progress);
        var reopened = ProgressFiles.readWorld(save);
        assertEquals(4400, reopened.siegeReadyAt());
        assertEquals(150, reopened.earnedXp());
        assertThrows(IllegalStateException.class, () -> reopened.completeSiege(4399, rules));
        assertEquals(150, reopened.completeSiege(4400, rules));

        legacy.getAsJsonObject("settings").add("siege",
            com.google.gson.JsonParser.parseString("{\"allowBaseDamage\":true,\"victoryXp\":175}"));
        Files.writeString(save, legacy.toString());
        var configured = ProgressFiles.readWorld(save).settings().withDifficulty(Difficulty.HARD).siege();
        assertEquals(new SiegeRules(true, 175, 180, 300), configured);
        assertThrows(IllegalArgumentException.class, () -> new SiegeRules(false, -1, 0, 30));
    }

    @Test
    void alpha52ChallengeProgressSurvivesUpgradeAndDistinctGoalsSurviveReload() throws IOException {
        var world = start(defaults());
        assertTrue(world.recordChallenge(WorldChallenge.CROPS));
        assertTrue(world.recordChallengeWorkstation("minecraft:crafting_table"));
        var first = ChunkCell.at(-32, 32);
        var second = ChunkCell.at(-16, 32);
        assertTrue(world.recordChallengeChunk(WorldChallenge.WAYSTONES, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.RAIL_CHUNKS, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.LAMPS, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.END_LIGHTS, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.RAIL_EXCURSIONS, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.DRY_DOCKS, first));
        assertTrue(world.recordChallengeChunk(WorldChallenge.LAVA_CROSSINGS, first));
        assertTrue(world.recordChallenge(WorldChallenge.SHELL_GUARD));
        Path save = directory.resolve("alpha52-challenges.json");
        ProgressFiles.writeWorld(save, world);
        var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var rules = json.getAsJsonObject("settings").getAsJsonObject("worldChallenges");
        for (var challenge : WorldChallenge.CATALOG.subList(45, WorldChallenge.CATALOG.size())) {
            rules.remove(challenge.id());
        }
        rules.getAsJsonObject(WorldChallenge.ORES.id()).addProperty("target", 30);
        Files.writeString(save, json.toString());
        var upgraded = ProgressFiles.readWorld(save);
        assertEquals(30, WorldChallenge.ORES.rule(upgraded.settings()).target());
        assertEquals(1, upgraded.challengeCount(WorldChallenge.CROPS));
        assertEquals(32, WorldChallenge.IRONWORKS.rule(upgraded.settings()).target());
        assertEquals(4, WorldChallenge.BRIDGES.rule(upgraded.settings()).target());
        assertEquals(4, WorldChallenge.END_LIGHTS.rule(upgraded.settings()).target());
        assertEquals(6, WorldChallenge.COPPER_SEAL.rule(upgraded.settings()).target());
        assertEquals(6, WorldChallenge.RAIL_EXCURSIONS.rule(upgraded.settings()).target());
        assertEquals(4, WorldChallenge.DRY_DOCKS.rule(upgraded.settings()).target());
        assertEquals(6, WorldChallenge.LAVA_CROSSINGS.rule(upgraded.settings()).target());
        assertEquals(4, WorldChallenge.SIGNAL_FIRES.rule(upgraded.settings()).target());
        assertEquals(6, WorldChallenge.VOID_SURVEY.rule(upgraded.settings()).target());
        assertEquals(1, upgraded.challengeCount(WorldChallenge.RAIL_EXCURSIONS));
        assertEquals(1, upgraded.challengeCount(WorldChallenge.SHELL_GUARD));
        assertFalse(upgraded.recordChallengeWorkstation("minecraft:dirt"));
        assertFalse(upgraded.recordChallengeWorkstation("minecraft:crafting_table"));
        assertTrue(upgraded.recordChallengeWorkstation("minecraft:furnace"));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.WAYSTONES, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.RAIL_CHUNKS, first));
        assertTrue(upgraded.recordChallengeChunk(WorldChallenge.BRIDGES, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.END_LIGHTS, first));
        assertTrue(upgraded.recordChallengeChunk(WorldChallenge.COPPER_SEAL, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.RAIL_EXCURSIONS, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.DRY_DOCKS, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.LAVA_CROSSINGS, first));
        assertTrue(upgraded.recordChallengeChunk(WorldChallenge.SIGNAL_FIRES, first));
        assertTrue(upgraded.recordChallengeChunk(WorldChallenge.VOID_SURVEY, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.BRIDGES, first));
        assertTrue(upgraded.recordChallengeChunk(WorldChallenge.ANCHORS, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.LAMPS, first));
        assertFalse(upgraded.recordChallengeChunk(WorldChallenge.ANCHORS, first));
        ProgressFiles.writeWorld(save, upgraded);
        var loaded = ProgressFiles.readWorld(save);
        assertFalse(loaded.recordChallengeWorkstation("minecraft:furnace"));
        assertEquals(2, loaded.challengeCount(WorldChallenge.WORKSHOPS));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.WAYSTONES, first));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.WAYSTONES, second));
        assertEquals(2, loaded.challengeCount(WorldChallenge.WAYSTONES));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.RAIL_CHUNKS, first));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.RAIL_CHUNKS, second));
        assertEquals(2, loaded.challengeCount(WorldChallenge.RAIL_CHUNKS));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.LAMPS, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.ANCHORS, first));
        assertEquals(1, loaded.challengeCount(WorldChallenge.LAMPS));
        assertEquals(1, loaded.challengeCount(WorldChallenge.ANCHORS));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.BRIDGES, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.END_LIGHTS, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.COPPER_SEAL, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.RAIL_EXCURSIONS, first));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.RAIL_EXCURSIONS, second));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.DRY_DOCKS, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.LAVA_CROSSINGS, first));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.DRY_DOCKS, second));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.LAVA_CROSSINGS, second));
        assertEquals(2, loaded.challengeCount(WorldChallenge.DRY_DOCKS));
        assertEquals(2, loaded.challengeCount(WorldChallenge.LAVA_CROSSINGS));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.SIGNAL_FIRES, first));
        assertFalse(loaded.recordChallengeChunk(WorldChallenge.VOID_SURVEY, first));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.SIGNAL_FIRES, second));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.VOID_SURVEY, second));
        assertEquals(2, loaded.challengeCount(WorldChallenge.SIGNAL_FIRES));
        assertEquals(2, loaded.challengeCount(WorldChallenge.VOID_SURVEY));
        assertTrue(loaded.recordChallengeChunk(WorldChallenge.BRIDGES, second));
        assertEquals(2, loaded.challengeCount(WorldChallenge.BRIDGES));
    }

    @Test
    void survivalGoalsSupportExactRulesWithoutAddingBundledPayouts() throws IOException {
        var original = defaults();
        var rules = new java.util.HashMap<>(original.advancementRewards());
        for (var goal : SurvivalGoal.values()) {
            String id = "frontierunbound:" + goal.path();
            assertFalse(original.advancementRewards().containsKey(id));
            rules.put(id, new AdvancementReward(5, AdvancementReward.Scope.PLAYER));
        }
        var edited = original.withAdvancementRewards(rules);
        assertEquals(original.advancementRewards().size() + SurvivalGoal.values().length, edited.advancementRewards().size());
        rules.put("frontierunbound:mining/undefined_goal", new AdvancementReward(5, AdvancementReward.Scope.PLAYER));
        assertThrows(IllegalArgumentException.class, () -> original.withAdvancementRewards(rules));
    }

    @Test
    void editedAdvancementRewardsRoundTripWithoutChangingOtherPresetFields() throws IOException {
        var original = defaults().withDifficulty(Difficulty.HARD)
            .withExpansionMode(FrontierSettings.ExpansionMode.CHUNK).withDimensions(DimensionRules.DISABLED.withEnabled(true));
        var replacement = Map.of("minecraft:story/mine_stone", new AdvancementReward(48, AdvancementReward.Scope.WORLD));
        var edited = original.withAdvancementRewards(replacement);
        assertEquals(original, edited.withAdvancementRewards(original.advancementRewards()));
        Path preset = directory.resolve("edited-advancement-rewards.json");
        ProgressFiles.writeSettings(preset, edited);
        assertEquals(edited, ProgressFiles.readSettings(preset));
        assertThrows(IllegalArgumentException.class, () -> original.withAdvancementRewards(
            Map.of("frontierunbound:progression/unbound", new AdvancementReward(10, AdvancementReward.Scope.PLAYER))));
    }

    @Test
    void configuredPlayerAdvancementCommitsBalanceAndPreviouslyClaimedStateTogether() throws IOException {
        var world = start(defaults());
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var credited = world.advancementRewardCopy(first, AdvancementReward.COMPASS_IN_STONE);
        assertEquals(0, world.earnedXp());
        assertEquals(20, credited.earnedXp());
        assertEquals(20, credited.spendableXp());
        assertEquals(20, credited.contribution(first));
        Path save = directory.resolve("advancement-claim.json");
        ProgressFiles.writeWorld(save, credited);
        var reloaded = ProgressFiles.readWorld(save);
        assertNull(reloaded.advancementRewardCopy(first, AdvancementReward.COMPASS_IN_STONE));
        var twice = reloaded.advancementRewardCopy(second, AdvancementReward.COMPASS_IN_STONE);
        assertEquals(40, twice.earnedXp());
        assertEquals(20, twice.contribution(second));
    }

    @Test
    void configuredWorldRewardsAreSharedAndHonorLegacyPerPlayerClaims() throws IOException {
        String advancement = "minecraft:story/mine_stone";
        var settings = withAdvancementRules("""
            {"minecraft:story/mine_stone":{"xp":45,"scope":"WORLD"}}
            """).withDifficulty(Difficulty.HARD);
        var world = start(settings);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var credited = world.advancementRewardCopy(first, advancement);
        assertEquals(45, credited.earnedXp());
        assertEquals(45, credited.spendableXp());
        assertEquals(0, credited.contribution(first));
        assertTrue(credited.claimedWorldAdvancement(advancement));
        Path save = directory.resolve("world-advancement-claim.json");
        ProgressFiles.writeWorld(save, credited);
        assertNull(ProgressFiles.readWorld(save).advancementRewardCopy(second, advancement));
        world.claim(WorldProgress.playerAdvancementClaim(first, advancement));
        assertNull(world.advancementRewardCopy(second, advancement));
    }

    @Test
    void configuredAdvancementRulesRequireExactEligibleIdsAndCanSuppressRewards() throws IOException {
        for (String forbidden : List.of("*", "minecraft:*", "frontierunbound:progression/survival",
            "frontierunbound:mastery/complete_legendary", "frontierunbound:nexus/foundations_of_power")) {
            assertThrows(IOException.class, () -> withAdvancementRules("""
                {"%s":{"xp":40,"scope":"WORLD"}}
                """.formatted(forbidden)));
        }
        assertThrows(IOException.class, () -> withAdvancementRules("""
            {"minecraft:story/mine_stone":{"xp":1}}
            """));
        var world = start(withAdvancementRules("""
            {"minecraft:story/mine_stone":{"xp":0,"scope":"PLAYER"}}
            """));
        assertNull(world.advancementRewardCopy(UUID.randomUUID(), "minecraft:story/mine_stone"));
        assertNull(world.advancementRewardCopy(UUID.randomUUID(), AdvancementReward.COMPASS_IN_STONE));
        assertTrue(world.settings().advancementRewards().containsKey("minecraft:story/mine_stone"));
    }

    private static FrontierSettings withAdvancementRules(String rules) throws IOException {
        var settings = new com.google.gson.Gson().toJsonTree(defaults()).getAsJsonObject();
        settings.add("advancementRewards", com.google.gson.JsonParser.parseString(rules));
        return ProgressFiles.readSettings(new StringReader(settings.toString()));
    }

    @Test
    void eachNamedDifficultyAwardsOnlyItsOwnMasteryAtCompletion() throws IOException {
        for (Difficulty preset : Difficulty.values()) {
            var world = start(defaults().withDifficulty(preset));
            assertNull(world.masteredDifficulty());
            world.award(null, Long.MAX_VALUE);
            var mastery = WorldAdvancements.completed(world).stream()
                .filter(id -> id.startsWith("mastery/complete_")).toList();
            assertEquals(preset == Difficulty.CUSTOM ? List.of() : List.of("mastery/complete_" + preset.id()), mastery);
        }
    }

    @Test
    void customMasteryRequiresACompletedPermanentlyLockedWorldAndSurvivesReload() throws IOException {
        String goal = "mastery/a_world_of_your_own";
        for (var mode : FrontierSettings.LockMode.values()) {
            var world = start(lock(defaults().withDifficulty(Difficulty.CUSTOM), mode));
            assertFalse(WorldAdvancements.completed(world).contains(goal));
            world.award(null, Long.MAX_VALUE);
            assertTrue(world.completed());
            boolean permanent = mode == FrontierSettings.LockMode.PERMANENT;
            assertEquals(permanent, WorldAdvancements.completed(world).contains(goal));
            Path save = directory.resolve("custom-mastery-" + mode.name() + ".json");
            ProgressFiles.writeWorld(save, world);
            assertEquals(permanent, WorldAdvancements.completed(ProgressFiles.readWorld(save)).contains(goal));
        }
    }

    @Test
    void changingPresetsBeforeCompletionDisqualifiesMasteryAcrossSaveAndTerritoryCopies() throws IOException {
        var world = start(defaults().withDifficulty(Difficulty.CASUAL).withExpansionMode(FrontierSettings.ExpansionMode.CHUNK));
        world.award(null, 200);
        world = world.claimedCopy(world.originChunk(), 2);
        world.changeDifficulty(Difficulty.LEGENDARY, false);
        Path save = directory.resolve("changed-difficulty.json");
        ProgressFiles.writeWorld(save, world);
        world = ProgressFiles.readWorld(save).purchasedUpgradeCopy("prospectors_ledger", 20, NexusTier.BASIC);
        world.changeDifficulty(Difficulty.CASUAL, false);
        world.award(null, Long.MAX_VALUE);
        assertTrue(world.completed());
        assertNull(world.masteredDifficulty());
    }

    @Test
    void rejectedChangesAndPostCompletionSwitchesPreserveEarnedMastery() throws IOException {
        var world = start(lock(defaults().withDifficulty(Difficulty.HARD), FrontierSettings.LockMode.SOFT));
        assertThrows(IllegalStateException.class, () -> world.changeDifficulty(Difficulty.LEGENDARY, false));
        world.changeDifficulty(Difficulty.HARD, true);
        world.award(null, Long.MAX_VALUE);
        assertEquals(Difficulty.HARD, world.masteredDifficulty());
        world.changeDifficulty(Difficulty.LEGENDARY, true);
        Path save = directory.resolve("completed-before-difficulty-switch.json");
        ProgressFiles.writeWorld(save, world);
        var resumed = ProgressFiles.readWorld(save);
        assertEquals(Difficulty.LEGENDARY, resumed.settings().difficulty());
        assertEquals(Difficulty.HARD, resumed.masteredDifficulty());
    }

    @Test
    void legacyMasteryUsesPermanentLocksAsProofOfUnchangedDifficulty() throws IOException {
        for (var mode : FrontierSettings.LockMode.values()) {
            var world = start(lock(defaults().withDifficulty(Difficulty.LEGENDARY), mode));
            world.award(null, Long.MAX_VALUE);
            Path save = directory.resolve("legacy-mastery-" + mode.name() + ".json");
            ProgressFiles.writeWorld(save, world);
            var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
            json.remove("difficultyHistory");
            Files.writeString(save, json.toString());
            var loaded = ProgressFiles.readWorld(save);
            assertTrue(loaded.completed());
            assertEquals(mode == FrontierSettings.LockMode.PERMANENT ? Difficulty.LEGENDARY : null, loaded.masteredDifficulty());
            ProgressFiles.writeWorld(save, loaded);
            assertEquals(loaded.masteredDifficulty(), ProgressFiles.readWorld(save).masteredDifficulty());
        }
    }

    @Test
    void sharedTerritoryGoalsUseActualAllocatedLand() throws IOException {
        var classic = start(defaults());
        assertFalse(WorldAdvancements.completed(classic).contains("territory/wider_horizon"));
        classic.award(null, 2);
        assertEquals(List.of("territory/wider_horizon"), WorldAdvancements.completed(classic));

        var directional = start(defaults().withExpansionMode(FrontierSettings.ExpansionMode.DIRECTIONAL));
        directional.award(null, 2);
        assertTrue(WorldAdvancements.completed(directional).isEmpty());
        assertEquals(List.of("territory/wider_horizon", "territory/take_a_bearing"),
            WorldAdvancements.completed(directional.expandedCopy(TerritoryBounds.Edge.EAST, 1)));

        var chunked = start(defaults().withExpansionMode(FrontierSettings.ExpansionMode.CHUNK));
        chunked.award(null, 8);
        assertTrue(WorldAdvancements.completed(chunked).isEmpty());
        var origin = chunked.originChunk();
        chunked = chunked.claimedCopy(origin, 2);
        assertEquals(List.of("territory/wider_horizon"), WorldAdvancements.completed(chunked));
        chunked = chunked.claimedCopy(new ChunkCell(origin.x() + 1, origin.z()), 6);
        assertEquals(List.of("territory/wider_horizon", "territory/plot_by_plot"), WorldAdvancements.completed(chunked));
    }

    @Test
    void upgradeGoalsCountBranchesAndBackfillFromTheSavedWorld() throws IOException {
        var world = start(defaults());
        world.award(null, 400);
        world = world.purchasedUpgradeCopy("prospectors_ledger", 20, NexusTier.BASIC);
        assertFalse(WorldAdvancements.completed(world).contains("nexus/branch_builder"));
        assertFalse(WorldAdvancements.completed(world).contains("nexus/the_whole_branch"));
        world = world.purchasedUpgradeCopy("deep_survey", 45, NexusTier.REINFORCED);
        world = world.purchasedUpgradeCopy("harvest_records", 20, NexusTier.BASIC);
        assertTrue(WorldAdvancements.completed(world).contains("nexus/foundations_of_power"));
        assertFalse(WorldAdvancements.completed(world).contains("nexus/a_place_for_every_tool"));
        assertFalse(WorldAdvancements.completed(world).contains("nexus/ancient_investment"));
        world = world.purchasedUpgradeCopy("vanguard_discipline", 65, NexusTier.ADVANCED);
        world = world.purchasedUpgradeCopy("foundry_charter", 110, NexusTier.ANCIENT);
        assertFalse(WorldAdvancements.completed(world).contains("nexus/upgrade_ladder"));
        world = world.purchasedUpgradeCopy("frontier_ward", 80, NexusTier.ENCHANTED);
        Path save = directory.resolve("advancement-backfill.json");
        ProgressFiles.writeWorld(save, world);
        var completed = WorldAdvancements.completed(ProgressFiles.readWorld(save));
        assertTrue(completed.contains("nexus/a_place_for_every_tool"));
        assertTrue(completed.contains("nexus/branch_builder"));
        assertTrue(completed.contains("nexus/ancient_investment"));
        assertTrue(completed.contains("nexus/the_whole_branch"));
        assertTrue(completed.contains("nexus/upgrade_ladder"));
        assertFalse(completed.contains("nexus/compass_in_stone"));
    }

    @Test
    void masteryGoalsRequireTheFinalMilestoneAndThePermanentLock() throws IOException {
        var base = defaults().withDifficulty(Difficulty.LEGENDARY);
        var unlocked = start(base);
        unlocked.award(null, Long.MAX_VALUE);
        assertFalse(WorldAdvancements.completed(unlocked).contains("mastery/no_turning_back"));
        var normal = start(lock(base.withDifficulty(Difficulty.NORMAL), FrontierSettings.LockMode.PERMANENT));
        normal.award(null, Long.MAX_VALUE);
        assertTrue(WorldAdvancements.completed(normal).contains("mastery/no_turning_back"));
        assertFalse(WorldAdvancements.completed(normal).contains("mastery/uncompromising"));
        var legendary = start(lock(base, FrontierSettings.LockMode.PERMANENT));
        assertFalse(WorldAdvancements.completed(legendary).contains("mastery/no_turning_back"));
        legendary.award(null, Long.MAX_VALUE);
        assertTrue(WorldAdvancements.completed(legendary).contains("mastery/no_turning_back"));
        assertTrue(WorldAdvancements.completed(legendary).contains("mastery/uncompromising"));
    }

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
    void chunkClaimsUseSpendableFxPAndPersistTheUnlockedShape() throws IOException {
        var settings = defaults().withExpansionMode(FrontierSettings.ExpansionMode.CHUNK);
        var origin = new WorldProgress.Origin(-1, 70, -16);
        var bootstrap = WorldProgress.start(settings, origin);
        var start = new ChunkCell(-1, -1);
        var east = new ChunkCell(0, -1);
        var south = new ChunkCell(-1, 0);
        assertEquals(start, bootstrap.originChunk());
        assertTrue(bootstrap.contains(-0.5, -15.5));
        assertFalse(bootstrap.contains(-1.5, -15.5));
        assertThrows(IllegalStateException.class, () -> bootstrap.claimedCopy(start, 2));
        bootstrap.award(null, 14);
        assertThrows(IllegalStateException.class, () -> bootstrap.claimedCopy(east, 2));
        assertThrows(IllegalStateException.class, () -> bootstrap.claimedCopy(start, 1));
        var first = bootstrap.claimedCopy(start, 2);
        assertEquals(14, bootstrap.spendableXp());
        assertEquals(12, first.spendableXp());
        assertTrue(first.contains(-16, -16));
        assertFalse(first.contains(Math.nextDown(-16.0), -8.5));
        assertFalse(first.contains(-16, 0));
        assertFalse(first.contains(Double.NaN, -8.5));
        assertThrows(IllegalStateException.class, () -> first.claimedCopy(new ChunkCell(0, 0), 6));
        assertThrows(IllegalStateException.class, () -> first.claimedCopy(east, 2));
        var eastward = first.claimedCopy(east, 6);
        assertThrows(IllegalStateException.class, () -> eastward.claimedCopy(east, 6));
        var combined = eastward.claimedCopy(south, 6);
        assertTrue(combined.contains(0, -0.25));
        assertTrue(combined.contains(-0.25, 0));
        assertFalse(combined.contains(0, 0));
        assertEquals(0, combined.spendableXp());
        assertEquals(14, combined.earnedXp());
        assertEquals(bootstrap.milestone(), combined.milestone());
        Path save = directory.resolve("chunks.json");
        ProgressFiles.writeWorld(save, combined);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(combined.chunkMap(), restored.chunkMap());
        assertEquals(combined.spendableXp(), restored.spendableXp());
        assertEquals(3, restored.chunkMap().size());
        assertEquals(-1, ChunkCell.index(Math.nextDown(0.0)));
    }

    @Test
    void chunkMapUsesItsConfiguredAdjacencyAndLimit() {
        var origin = new ChunkCell(0, 0);
        var diagonal = new ChunkCell(1, 1);
        var rules = new ChunkRules(2, 7, 2, ChunkRules.Adjacency.EDGE_OR_CORNER);
        var home = new ChunkTerritory(Set.of(origin));
        var map = new ChunkMap(home, rules);
        assertEquals(7, map.cost());
        assertEquals(ChunkMap.Status.AVAILABLE, map.status(diagonal, origin));
        assertEquals(ChunkMap.Status.NOT_ADJACENT, map.status(new ChunkCell(2, 2), origin));
        var claimed = home.with(diagonal);
        claimed.validate(origin, rules);
        assertThrows(IllegalArgumentException.class, () -> claimed.validate(origin,
            new ChunkRules(2, 7, 2, ChunkRules.Adjacency.EDGE)));
        assertEquals(ChunkMap.Status.FULL, new ChunkMap(claimed, rules).status(new ChunkCell(0, 1), origin));
    }

    @Test
    void dimensionProgressionKeepsIndependentSharedAndLinkedMilestones() throws IOException {
        String independent = "example:independent";
        String shared = "example:shared";
        String linked = "example:linked";
        var settings = defaults().withDimensions(new DimensionRules(true, Map.of(
            independent, dimensionRule(DimensionRules.Mode.INDEPENDENT, 10, 200, 0),
            shared, dimensionRule(DimensionRules.Mode.SHARED, 0, 100, 0),
            linked, dimensionRule(DimensionRules.Mode.LINKED, 10, 200, 250))));
        var world = start(settings);
        var arrival = new WorldProgress.Origin(-27, 66, 7);
        assertFalse(world.canEnter(independent));
        assertFalse(world.enterDimension(independent, arrival));
        assertTrue(world.enterDimension(shared, arrival));
        world.award(null, 100);
        assertTrue(world.enterDimension(independent, arrival));
        assertTrue(world.enterDimension(linked, arrival));
        assertEquals(1, world.dimension(shared).step());
        assertEquals(100, DimensionOverview.from(shared, world).earned());
        assertEquals(0, world.awardDimension(shared, 200));
        assertEquals(200, world.awardDimension(independent, 200));
        assertEquals(200, world.awardDimension(linked, 200));
        assertEquals(1, world.dimension(independent).step());
        assertEquals(0, world.dimension(linked).step());
        assertEquals(100, world.earnedXp());
        world.award(null, 150);
        assertEquals(1, world.dimension(linked).step());
        world.changeDifficulty(Difficulty.LEGENDARY, false);
        assertEquals(1, world.dimension(linked).step());

        Path save = directory.resolve("dimensions.json");
        ProgressFiles.writeWorld(save, world);
        var restored = ProgressFiles.readWorld(save);
        assertEquals(world.dimension(independent), restored.dimension(independent));
        assertEquals(world.dimension(linked), restored.dimension(linked));
        assertEquals(world.dimension(shared), restored.dimension(shared));
        assertEquals(250, restored.earnedXp());
    }

    @Test
    void vanillaDimensionExpansionGoalsFollowSavedIndependentAndSharedSteps() throws IOException {
        var vanilla = DimensionRules.DISABLED.withEnabled(true);
        var nether = vanilla.rule(DimensionRules.NETHER);
        var end = new DimensionRules.Rule(DimensionRules.Mode.SHARED, 8800, BigDecimal.ONE,
            List.of(new DimensionRules.Step(0, 256, 0), new DimensionRules.Step(9000, 512, 0)), List.of());
        var world = start(defaults().withDimensions(new DimensionRules(true,
            Map.of(DimensionRules.NETHER, nether, DimensionRules.END, end))));
        world.award(null, 8800);
        assertTrue(world.enterDimension(DimensionRules.NETHER, new WorldProgress.Origin(5, 72, 0)));
        assertTrue(world.enterDimension(DimensionRules.END, new WorldProgress.Origin(100, 49, 0)));
        assertEquals(0, WorldAdvancements.expandedDimensionCount(world));
        assertFalse(WorldAdvancements.completed(world).contains("dimensions/the_end_unfolds"));

        world.awardDimension(DimensionRules.NETHER, 500);
        assertEquals(1, WorldAdvancements.expandedDimensionCount(world));
        assertTrue(WorldAdvancements.completed(world).contains("dimensions/charted_depths"));
        assertFalse(WorldAdvancements.completed(world).contains("dimensions/the_end_unfolds"));

        world.award(null, 200);
        assertEquals(2, WorldAdvancements.expandedDimensionCount(world));
        assertEquals(2, WorldAdvancements.dimensionGoalCount(world));
        assertFalse(WorldAdvancements.completed(world).contains("dimensions/boundless_horizons"));
        world.awardDimension(DimensionRules.NETHER, 29_499);
        assertEquals(2, WorldAdvancements.dimensionGoalCount(world));
        world.awardDimension(DimensionRules.NETHER, 1);
        assertEquals(3, WorldAdvancements.dimensionGoalCount(world));
        Path save = directory.resolve("dimension-goals.json");
        ProgressFiles.writeWorld(save, world);
        var completed = WorldAdvancements.completed(ProgressFiles.readWorld(save));
        assertTrue(completed.contains("dimensions/the_end_unfolds"));
        assertTrue(completed.contains("dimensions/boundless_horizons"));
        assertFalse(AdvancementReward.accepts("frontierunbound:dimensions/the_end_unfolds"));
        assertFalse(AdvancementReward.accepts("frontierunbound:dimensions/boundless_horizons"));
    }

    @Test
    void optedInEndTerritoryAlwaysCoversTheVanillaArrivalAndArena() throws IOException {
        var settings = defaults().withDimensions(DimensionRules.DISABLED.withEnabled(true));
        var world = start(settings);
        world.award(null, 8800);
        assertTrue(world.enterDimension(DimensionRules.END, new WorldProgress.Origin(100, 49, 0)));
        var end = world.dimension(DimensionRules.END);
        var bounds = end.bounds(settings.dimensions().rule(DimensionRules.END));
        assertEquals(256, bounds.width());
        assertTrue(bounds.contains(100.5, 0.5));
        assertTrue(bounds.contains(0.5, 0.5));
        assertFalse(bounds.contains(256.0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> new DimensionRules(true, Map.of(
            DimensionRules.END, dimensionRule(DimensionRules.Mode.INDEPENDENT, 0, 10, 0))));
    }

    @Test
    void surveyLinesPurchasesOnceAndUpdatesTheServerQuoteAcrossSaves() throws IOException {
        var classic = start(defaults());
        assertEquals(UpgradeDefinition.Status.WRONG_MODE, classic.upgradeStatus(classic.upgrade(SurveyUpgrade.ID)));
        var world = start(defaults().withExpansionMode(FrontierSettings.ExpansionMode.CHUNK)
            .withDimensions(DimensionRules.DISABLED.withEnabled(true)));
        var survey = world.upgrade(SurveyUpgrade.ID);
        assertEquals(UpgradeDefinition.Status.STARTING_CHUNK, world.upgradeStatus(survey));
        assertThrows(IllegalStateException.class, () -> world.purchasedUpgradeCopy(survey.id(), 12, NexusTier.BASIC));
        world.award(null, 35);
        var ready = world.claimedCopy(world.originChunk(), 2);
        assertEquals(UpgradeDefinition.Status.AVAILABLE, ready.upgradeStatus(survey));
        assertThrows(IllegalStateException.class, () -> ready.purchasedUpgradeCopy(survey.id(), 11, NexusTier.BASIC));

        var upgraded = ready.purchasedUpgradeCopy(survey.id(), 12, NexusTier.BASIC);
        assertEquals(33, ready.spendableXp());
        assertEquals(21, upgraded.spendableXp());
        assertEquals(35, upgraded.earnedXp());
        assertEquals(5, upgraded.chunkMap().cost());
        var neighbour = new ChunkCell(upgraded.originChunk().x() + 1, upgraded.originChunk().z());
        assertThrows(IllegalStateException.class, () -> upgraded.claimedCopy(neighbour, 6));
        var claimed = upgraded.claimedCopy(neighbour, 5);
        Path save = directory.resolve("survey-lines.json");
        ProgressFiles.writeWorld(save, claimed);
        var loaded = ProgressFiles.readWorld(save);
        assertEquals(UpgradeDefinition.Status.OWNED, loaded.upgradeStatus(survey));
        assertEquals(5, loaded.chunkMap().cost());
        assertEquals(2, loaded.chunkMap().size());
        assertEquals(16, loaded.spendableXp());
        assertTrue(loaded.settings().dimensions().enabled());
        assertThrows(IllegalStateException.class, () -> loaded.purchasedUpgradeCopy(survey.id(), 12, NexusTier.BASIC));
    }

    @Test
    void surveySavingsRoundDownSafelyForAnySupportedChunkCost() {
        assertEquals(1, UpgradeDefinition.discountedCost(1, 20));
        assertEquals(5, UpgradeDefinition.discountedCost(6, 20));
        assertEquals(7_378_697_629_483_820_646L, UpgradeDefinition.discountedCost(Long.MAX_VALUE, 20));
    }

    @Test
    void legacySurveySaveKeepsItsTuningAndCanBuyTheNextTier() throws IOException {
        var original = defaults().withExpansionMode(FrontierSettings.ExpansionMode.CHUNK);
        var legacy = new FrontierSettings(1, original.difficulty(), original.customMultiplier(), original.difficultyLock(),
            original.startingWidth(), original.maximumWidth(), original.animationTicks(), original.starterKit(),
            original.milestones(), original.rewards(), original.expansionMode(), original.chunkRules(), original.dimensions(),
            new SurveyUpgrade(9, 18), null);
        var world = new WorldProgress(WorldProgress.SURVEY_VERSION, legacy, new WorldProgress.Origin(0, 64, 0), 100, 89, 0,
            Map.of(), Set.of(), Map.of(), null, ChunkTerritory.BOOTSTRAP.with(new ChunkCell(0, 0)), null,
            Set.of(SurveyUpgrade.ID), null, null, null, 0, null, null, null, null, null);
        Path save = directory.resolve("alpha-9-survey.json");
        ProgressFiles.writeWorld(save, world);
        var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        json.getAsJsonObject("settings").remove("upgrades");
        Files.writeString(save, json.toString());

        var loaded = ProgressFiles.readWorld(save);
        assertTrue(loaded.ownsUpgrade(SurveyUpgrade.ID));
        assertEquals(9, loaded.upgrade(SurveyUpgrade.ID).price());
        assertEquals(18, loaded.upgrade(SurveyUpgrade.ID).value());
        assertEquals(5, loaded.chunkMap().cost());
        assertThrows(IllegalStateException.class, () -> loaded.purchasedUpgradeCopy("chartered_routes", 35, NexusTier.BASIC));
        var expanded = loaded.purchasedUpgradeCopy("chartered_routes", 35, NexusTier.REINFORCED);
        assertEquals(4, expanded.chunkMap().cost());
        assertEquals(54, expanded.spendableXp());
    }

    @Test
    void activityUpgradesRequireTheirPrerequisitesAndUseTheStrongestEligibleBonus() throws IOException {
        var world = start(defaults());
        world.award(null, 100);
        assertEquals(UpgradeDefinition.Status.PREREQUISITE, world.upgradeStatus(world.upgrade("deep_survey")));
        assertThrows(IllegalStateException.class, () -> world.purchasedUpgradeCopy("deep_survey", 45, NexusTier.REINFORCED));
        var upgraded = world.purchasedUpgradeCopy("prospectors_ledger", 20, NexusTier.BASIC)
            .purchasedUpgradeCopy("deep_survey", 45, NexusTier.REINFORCED)
            .purchasedUpgradeCopy("harvest_records", 20, NexusTier.BASIC);
        assertEquals(0, upgraded.improvedReward(FrontierSettings.Activity.MINE, 0));
        assertEquals(5, upgraded.improvedReward(FrontierSettings.Activity.MINE, 3));
        assertEquals(4, upgraded.improvedReward(FrontierSettings.Activity.HARVEST, 3));
        assertEquals(Long.MAX_VALUE, upgraded.improvedReward(FrontierSettings.Activity.MINE, Long.MAX_VALUE));
        assertEquals(100, upgraded.earnedXp());
        assertEquals(15, upgraded.spendableXp());
        Path save = directory.resolve("activity-upgrades.json");
        ProgressFiles.writeWorld(save, upgraded);
        assertTrue(ProgressFiles.readWorld(save).ownsUpgrade("deep_survey"));
    }

    @Test
    void advancedUpgradesRequireTheirTierAndOnlyImprovePositiveMatchingRewards() throws IOException {
        var world = start(defaults());
        world.award(null, 120);
        assertThrows(IllegalStateException.class,
            () -> world.purchasedUpgradeCopy("vanguard_discipline", 65, NexusTier.REINFORCED));
        assertThrows(IllegalStateException.class,
            () -> world.purchasedUpgradeCopy("cartographers_log", 55, NexusTier.REINFORCED));
        var advanced = world.purchasedUpgradeCopy("vanguard_discipline", 65, NexusTier.ADVANCED)
            .purchasedUpgradeCopy("cartographers_log", 55, NexusTier.ADVANCED);
        assertEquals(0, advanced.spendableXp());
        assertEquals(120, advanced.earnedXp());
        assertEquals(7, advanced.improvedReward(FrontierSettings.Activity.KILL, 5));
        assertEquals(115, advanced.improvedReward(FrontierSettings.Activity.BIOME, 100));
        assertEquals(0, advanced.improvedReward(FrontierSettings.Activity.KILL, 0));
        assertEquals(0, advanced.improvedReward(FrontierSettings.Activity.BIOME, 0));
        assertEquals(250, advanced.improvedReward(FrontierSettings.Activity.DIMENSION, 250));
        assertEquals(Long.MAX_VALUE, advanced.improvedReward(FrontierSettings.Activity.BIOME, Long.MAX_VALUE - 1));
    }

    @Test
    void migrationExpandsTheOldBundledCatalogAndKeepsCustomCatalogs() throws IOException {
        var world = start(defaults());
        world.award(null, 120);
        var upgraded = world.purchasedUpgradeCopy("prospectors_ledger", 20, NexusTier.BASIC);
        Path save = directory.resolve("alpha-10-catalog.json");
        ProgressFiles.writeWorld(save, upgraded);
        var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var oldCatalog = new com.google.gson.Gson().toJsonTree(UpgradeDefinition.reinforcedDefaults(SurveyUpgrade.DEFAULT));
        json.getAsJsonObject("settings").add("upgrades", oldCatalog);
        json.remove("upgradeCatalogVersion");
        Files.writeString(save, json.toString());
        var migrated = ProgressFiles.readWorld(save);
        assertEquals(12, migrated.settings().upgrades().size());
        assertTrue(migrated.ownsUpgrade("prospectors_ledger"));
        assertEquals(100, migrated.spendableXp());

        json.addProperty("upgradeCatalogVersion", 1);
        Files.writeString(save, json.toString());
        assertEquals(6, ProgressFiles.readWorld(save).settings().upgrades().size());

        json.remove("upgradeCatalogVersion");
        oldCatalog.getAsJsonArray().get(0).getAsJsonObject().addProperty("price", 13);
        Files.writeString(save, json.toString());
        var custom = ProgressFiles.readWorld(save);
        assertEquals(6, custom.settings().upgrades().size());
        assertEquals(13, custom.upgrade(SurveyUpgrade.ID).price());
        assertTrue(custom.ownsUpgrade("prospectors_ledger"));
    }

    @Test
    void ancientUpgradesMigrateAndFortuneRollsOnlyOnEligibleRewards() throws IOException {
        var world = start(defaults());
        world.award(null, 250);
        var enchanted = world.purchasedUpgradeCopy("frontier_ward", 80, NexusTier.ENCHANTED);
        Path save = directory.resolve("alpha-12-catalog.json");
        ProgressFiles.writeWorld(save, enchanted);
        var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        var settings = json.getAsJsonObject("settings");
        settings.add("upgrades", new com.google.gson.Gson().toJsonTree(UpgradeDefinition.enchantedDefaults(SurveyUpgrade.DEFAULT)));
        settings.remove("furnaceRewards");
        json.addProperty("upgradeCatalogVersion", 2);
        Files.writeString(save, json.toString());

        var migrated = ProgressFiles.readWorld(save);
        assertTrue(migrated.ownsUpgrade("frontier_ward"));
        assertEquals(170, migrated.spendableXp());
        assertEquals(FrontierSettings.FurnaceRewards.DEFAULT, migrated.settings().furnaceRewards());
        assertEquals(12, migrated.settings().upgrades().size());
        assertEquals(12, migrated.fortuneReward(12, () -> fail("Fortune is unowned")));
        assertThrows(IllegalStateException.class,
            () -> migrated.purchasedUpgradeCopy("prospectors_luck", 100, NexusTier.ENCHANTED));
        var ancient = migrated.purchasedUpgradeCopy("prospectors_luck", 100, NexusTier.ANCIENT);
        assertEquals(22, ancient.fortuneReward(12, () -> 14));
        assertEquals(12, ancient.fortuneReward(12, () -> 15));
        assertEquals(0, ancient.fortuneReward(0, () -> fail("Unrewarded ore should not roll")));
        assertEquals(Long.MAX_VALUE, ancient.fortuneReward(Long.MAX_VALUE - 3, () -> 0));
    }

    @Test
    void furnaceAllowanceIsSharedAndSurvivesBuyingAnUpgradeAndReloading() throws IOException {
        var world = start(defaults());
        world.award(null, 300);
        String copper = "minecraft:copper_ingot_from_smelting_raw_copper";
        String iron = "minecraft:iron_ingot_from_smelting_raw_iron";
        assertEquals(0, world.awardFurnace(copper, 36_000));
        var foundry = world.purchasedUpgradeCopy("foundry_charter", 110, NexusTier.ANCIENT);
        assertEquals(0, foundry.awardFurnace("minecraft:stone", 36_000));
        assertFalse(WorldAdvancements.completed(foundry).contains("nexus/foundry_output"));
        assertEquals(2, foundry.awardFurnace(copper, 36_000));
        assertTrue(WorldAdvancements.completed(foundry).contains("nexus/foundry_output"));
        assertFalse(WorldAdvancements.completed(foundry).contains("nexus/foundry_shift"));
        var purchased = foundry.purchasedUpgradeCopy("prospectors_luck", 100, NexusTier.ANCIENT);
        for (int i = 0; i < 59; i++) {
            assertEquals(2, purchased.awardFurnace(iron, 36_000));
        }
        assertEquals(0, purchased.awardFurnace(copper, 47_999));
        assertTrue(WorldAdvancements.completed(purchased).contains("nexus/foundry_shift"));
        assertEquals(420, purchased.earnedXp());
        assertEquals(210, purchased.spendableXp());
        Path save = directory.resolve("furnace-allowance.json");
        ProgressFiles.writeWorld(save, purchased);
        var oldSave = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        assertTrue(oldSave.getAsJsonArray("claims").remove(new com.google.gson.JsonPrimitive("foundry/full_shift")));
        Files.writeString(save, oldSave.toString());
        var loaded = ProgressFiles.readWorld(save);
        assertEquals(0, loaded.awardFurnace(iron, 100));
        assertEquals(0, loaded.furnaceRemaining(47_999));
        assertEquals(120, loaded.furnaceRemaining(48_000));
        assertTrue(WorldAdvancements.completed(loaded).contains("nexus/foundry_output"));
        assertTrue(WorldAdvancements.completed(loaded).contains("nexus/foundry_shift"));
        assertEquals(2, loaded.awardFurnace(iron, 48_000));
        assertEquals(118, loaded.furnaceRemaining(48_000));
        ProgressFiles.writeWorld(save, loaded);
        assertTrue(WorldAdvancements.completed(ProgressFiles.readWorld(save)).contains("nexus/foundry_shift"));
    }

    @Test
    void priorAdvancedCatalogGainsBothEnchantedDefinitionsAndKeepsPurchasedIds() throws IOException {
        var world = start(defaults());
        world.award(null, 200);
        var advanced = world.purchasedUpgradeCopy("vanguard_discipline", 65, NexusTier.ADVANCED);
        Path save = directory.resolve("alpha-11-catalog.json");
        ProgressFiles.writeWorld(save, advanced);
        var json = com.google.gson.JsonParser.parseString(Files.readString(save)).getAsJsonObject();
        json.getAsJsonObject("settings").add("upgrades", new com.google.gson.Gson()
            .toJsonTree(UpgradeDefinition.advancedDefaults(SurveyUpgrade.DEFAULT)));
        json.addProperty("upgradeCatalogVersion", 1);
        Files.writeString(save, json.toString());

        var migrated = ProgressFiles.readWorld(save);
        assertEquals(12, migrated.settings().upgrades().size());
        assertTrue(migrated.ownsUpgrade("vanguard_discipline"));
        assertEquals(135, migrated.spendableXp());
        assertEquals(10F, migrated.reduceHostileDamage(10F));
        assertThrows(IllegalStateException.class,
            () -> migrated.purchasedUpgradeCopy("frontier_ward", 80, NexusTier.ADVANCED));
        var warded = migrated.purchasedUpgradeCopy("frontier_ward", 80, NexusTier.ENCHANTED);
        assertEquals(8F, warded.reduceHostileDamage(10F), 0.0001F);
        assertEquals(55, warded.spendableXp());
        assertEquals(UpgradeDefinition.Status.NETHER_INACTIVE, warded.upgradeStatus(warded.upgrade("nether_wayfinding")));
    }

    @Test
    void netherWayfindingReevaluatesTheBorderAndLeavesTheEntryGateAndEndAlone() throws IOException {
        var dimensions = DimensionRules.DISABLED.withEnabled(true);
        var world = start(defaults().withDimensions(dimensions));
        world.award(null, 119);
        assertEquals(500, DimensionOverview.from(DimensionRules.NETHER, world).nextXp());
        var early = world.purchasedUpgradeCopy("nether_wayfinding", 90, NexusTier.ENCHANTED);
        assertFalse(WorldAdvancements.completed(early).contains("nexus/wayfinders_charter"));
        assertFalse(early.canEnter(DimensionRules.NETHER));
        assertEquals(120, DimensionOverview.from(DimensionRules.NETHER, early).entryXp());
        assertEquals(400, DimensionOverview.from(DimensionRules.NETHER, early).nextXp());
        assertEquals(5000, DimensionOverview.from(DimensionRules.END, early).nextXp());

        world.award(null, 1);
        assertTrue(world.enterDimension(DimensionRules.NETHER, new WorldProgress.Origin(0, 64, 0)));
        world.awardDimension(DimensionRules.NETHER, 450);
        assertEquals(64, DimensionOverview.from(DimensionRules.NETHER, world).width());
        assertFalse(WorldAdvancements.completed(world).contains("nexus/wayfinders_charter"));
        var expanded = world.purchasedUpgradeCopy("nether_wayfinding", 90, NexusTier.ENCHANTED);
        assertTrue(WorldAdvancements.completed(expanded).contains("nexus/wayfinders_charter"));
        assertEquals(96, DimensionOverview.from(DimensionRules.NETHER, expanded).width());
        assertEquals(1200, DimensionOverview.from(DimensionRules.NETHER, expanded).nextXp());
        assertEquals(450, expanded.dimension(DimensionRules.NETHER).spendable());
        assertEquals(120, expanded.earnedXp());
        Path save = directory.resolve("nether-wayfinding.json");
        ProgressFiles.writeWorld(save, expanded);
        assertEquals(96, DimensionOverview.from(DimensionRules.NETHER, ProgressFiles.readWorld(save)).width());
    }

    @Test
    void netherWayfindingPreservesLinkedOverworldRequirements() throws IOException {
        var rules = new DimensionRules(true, Map.of(DimensionRules.NETHER,
            new DimensionRules.Rule(DimensionRules.Mode.LINKED, 120, BigDecimal.ONE, List.of(
                new DimensionRules.Step(0, 64, 0), new DimensionRules.Step(500, 96, 900)), List.of())));
        var world = start(defaults().withDimensions(rules));
        world.award(null, 120);
        assertTrue(world.enterDimension(DimensionRules.NETHER, new WorldProgress.Origin(0, 64, 0)));
        world.awardDimension(DimensionRules.NETHER, 450);
        var upgraded = world.purchasedUpgradeCopy("nether_wayfinding", 90, NexusTier.ENCHANTED);
        var blocked = DimensionOverview.from(DimensionRules.NETHER, upgraded);
        assertEquals(64, blocked.width());
        assertEquals(400, blocked.nextXp());
        assertEquals(900, blocked.nextOverworldXp());
        upgraded.award(null, 780);
        assertEquals(96, DimensionOverview.from(DimensionRules.NETHER, upgraded).width());
    }

    @Test
    void customCatalogRejectsDuplicateMissingAndCircularPrerequisites() {
        var first = new UpgradeDefinition("first", "First", UpgradeDefinition.Branch.MINING, NexusTier.BASIC,
            1, UpgradeDefinition.Effect.MINING_BONUS, 1, List.of("second"));
        var second = new UpgradeDefinition("second", "Second", UpgradeDefinition.Branch.MINING, NexusTier.REINFORCED,
            2, UpgradeDefinition.Effect.MINING_BONUS, 2, List.of("first"));
        assertThrows(IllegalArgumentException.class, () -> UpgradeDefinition.validated(List.of(first, first)));
        assertThrows(IllegalArgumentException.class, () -> UpgradeDefinition.validated(List.of(first)));
        assertThrows(IllegalArgumentException.class, () -> UpgradeDefinition.validated(List.of(first, second)));
    }

    private static DimensionRules.Rule dimensionRule(DimensionRules.Mode mode, long entry, long xp, long worldXp) {
        return new DimensionRules.Rule(mode, entry, BigDecimal.ONE,
            List.of(new DimensionRules.Step(0, 16, 0), new DimensionRules.Step(xp, 32, worldXp)), List.of());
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
