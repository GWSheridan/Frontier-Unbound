package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.io.IOException;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;

public final class FrontierDatapackSettings {
    public static final FrontierDatapackSettings EMPTY =
        new FrontierDatapackSettings(CampaignDatapack.EMPTY, UpgradeDatapack.EMPTY, ChallengeDatapack.EMPTY);

    private final CampaignDatapack campaign;
    private final UpgradeDatapack upgrades;
    private final ChallengeDatapack challenges;

    private FrontierDatapackSettings(CampaignDatapack campaign, UpgradeDatapack upgrades, ChallengeDatapack challenges) {
        this.campaign = campaign;
        this.upgrades = upgrades;
        this.challenges = challenges;
    }

    public static FrontierDatapackSettings load(ResourceManager manager) {
        return new FrontierDatapackSettings(CampaignDatapack.load(manager), UpgradeDatapack.load(manager),
            ChallengeDatapack.load(manager));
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

    public FrontierSettings apply(FrontierSettings settings) throws IOException {
        return challenges.apply(upgrades.apply(campaign.apply(settings)));
    }

    public interface Access {
        FrontierDatapackSettings frontier$settings();

        void frontier$setSettings(FrontierDatapackSettings settings);
    }
}
