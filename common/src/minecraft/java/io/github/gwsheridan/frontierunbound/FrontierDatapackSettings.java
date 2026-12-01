package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.io.IOException;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.packs.resources.ResourceManager;

public final class FrontierDatapackSettings {
    public static final FrontierDatapackSettings EMPTY =
        new FrontierDatapackSettings(CampaignDatapack.EMPTY, UpgradeDatapack.EMPTY, ChallengeDatapack.EMPTY,
            DimensionDatapack.EMPTY, AdvancementRewardDatapack.EMPTY, DifficultyDatapack.EMPTY);

    private final CampaignDatapack campaign;
    private final UpgradeDatapack upgrades;
    private final ChallengeDatapack challenges;
    private final DimensionDatapack dimensions;
    private final AdvancementRewardDatapack advancementRewards;
    private final DifficultyDatapack difficulties;

    private FrontierDatapackSettings(CampaignDatapack campaign, UpgradeDatapack upgrades, ChallengeDatapack challenges,
                                     DimensionDatapack dimensions, AdvancementRewardDatapack advancementRewards,
                                     DifficultyDatapack difficulties) {
        this.campaign = campaign;
        this.upgrades = upgrades;
        this.challenges = challenges;
        this.dimensions = dimensions;
        this.advancementRewards = advancementRewards;
        this.difficulties = difficulties;
    }

    public static FrontierDatapackSettings load(ResourceManager manager) {
        return new FrontierDatapackSettings(CampaignDatapack.load(manager), UpgradeDatapack.load(manager),
            ChallengeDatapack.load(manager), DimensionDatapack.load(manager), AdvancementRewardDatapack.load(manager),
            DifficultyDatapack.load(manager));
    }

    public static FrontierDatapackSettings from(ReloadableServerResources resources) {
        return ((Access) resources).frontier$settings();
    }

    public CampaignDatapack campaign() {
        return campaign;
    }

    public int upgradeCount() {
        return upgrades.definitions().size();
    }

    public int challengeCount() {
        return challenges.definitions().size();
    }

    public Set<String> challengeIds() {
        return challenges.definitions().stream().map(CustomWorldChallenge::id).collect(Collectors.toUnmodifiableSet());
    }

    public static void validateChallengeEntry(CustomWorldChallenge challenge) throws IOException {
        ChallengeDatapack.validateEntry(challenge);
    }

    public int dimensionCount() {
        return dimensions.rules().size();
    }

    public Set<String> dimensionRuleIds() {
        return dimensions.rules().keySet();
    }

    public Set<String> advancementRewardIds() {
        return advancementRewards.rewards().keySet();
    }

    public int difficultyCount() {
        return difficulties.definitions().size();
    }

    public Set<String> difficultyPresetIds() {
        return difficulties.definitions().keySet();
    }

    public FrontierSettings apply(FrontierSettings settings, MinecraftServer server) throws IOException {
        return apply(settings, id -> server.levelKeys().contains(ResourceKey.create(Registries.DIMENSION, id)),
            server.getAdvancements());
    }

    public FrontierSettings apply(FrontierSettings settings, Predicate<Identifier> dimensionExists,
                                  ServerAdvancementManager advancements) throws IOException {
        var configured = dimensions.apply(challenges.apply(upgrades.apply(campaign.apply(settings))), dimensionExists);
        return difficulties.apply(advancementRewards.apply(configured, advancements));
    }

    public interface Access {
        FrontierDatapackSettings frontier$settings();

        void frontier$setSettings(FrontierDatapackSettings settings);
    }
}
