package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.io.IOException;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;

public final class FrontierDatapackSettings {
    public static final FrontierDatapackSettings EMPTY =
        new FrontierDatapackSettings(CampaignDatapack.EMPTY, UpgradeDatapack.EMPTY, ChallengeDatapack.EMPTY, DimensionDatapack.EMPTY);

    private final CampaignDatapack campaign;
    private final UpgradeDatapack upgrades;
    private final ChallengeDatapack challenges;
    private final DimensionDatapack dimensions;

    private FrontierDatapackSettings(CampaignDatapack campaign, UpgradeDatapack upgrades, ChallengeDatapack challenges,
                                     DimensionDatapack dimensions) {
        this.campaign = campaign;
        this.upgrades = upgrades;
        this.challenges = challenges;
        this.dimensions = dimensions;
    }

    public static FrontierDatapackSettings load(ResourceManager manager) {
        return new FrontierDatapackSettings(CampaignDatapack.load(manager), UpgradeDatapack.load(manager),
            ChallengeDatapack.load(manager), DimensionDatapack.load(manager));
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

    public int dimensionCount() {
        return dimensions.rules().size();
    }

    public FrontierSettings apply(FrontierSettings settings, MinecraftServer server) throws IOException {
        return apply(settings, id -> server.levelKeys().contains(ResourceKey.create(Registries.DIMENSION, id)));
    }

    public FrontierSettings apply(FrontierSettings settings, Predicate<Identifier> dimensionExists) throws IOException {
        return dimensions.apply(challenges.apply(upgrades.apply(campaign.apply(settings))), dimensionExists);
    }

    public interface Access {
        FrontierDatapackSettings frontier$settings();

        void frontier$setSettings(FrontierDatapackSettings settings);
    }
}
