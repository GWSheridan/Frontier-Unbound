package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Milestone;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;

public final class CampaignDatapack {
    public static final CampaignDatapack EMPTY = new CampaignDatapack(null, List.of(), null);
    private static final Identifier FILE = Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "progression_stages.json");

    private final String source;
    private final List<Milestone> milestones;
    private final String error;

    private CampaignDatapack(String source, List<Milestone> milestones, String error) {
        this.source = source;
        this.milestones = milestones;
        this.error = error;
    }

    public static CampaignDatapack load(ResourceManager manager) {
        var found = manager.getResource(FILE);
        if (found.isEmpty()) {
            return EMPTY;
        }
        var resource = found.orElseThrow();
        try (var reader = resource.openAsReader()) {
            return new CampaignDatapack(resource.sourcePackId(), ProgressFiles.readCampaign(reader), null);
        } catch (IOException e) {
            return new CampaignDatapack(resource.sourcePackId(), List.of(),
                FILE + " (" + resource.sourcePackId() + "): " + e.getMessage());
        }
    }

    public static CampaignDatapack from(ReloadableServerResources resources) {
        return ((Access) resources).frontier$campaign();
    }

    public String source() {
        return source;
    }

    public FrontierSettings apply(FrontierSettings settings) throws IOException {
        if (error != null) {
            throw new IOException(error);
        }
        return source == null ? settings : settings.withMilestones(milestones);
    }

    public interface Access {
        CampaignDatapack frontier$campaign();

        void frontier$setCampaign(CampaignDatapack campaign);
    }
}
