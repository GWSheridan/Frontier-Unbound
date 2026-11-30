package io.github.gwsheridan.frontierunbound.progression;

import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Rank;

public record PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp,
                            Long frontierChampionXp, Long realmConquerorXp) {
    public static final PrestigeRules DEFAULT = new PrestigeRules(null, null, null, null, null);

    public PrestigeRules(Boolean enabled, Long worldExplorerXp) {
        this(enabled, worldExplorerXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp, Long frontierChampionXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, frontierChampionXp, null);
    }

    public PrestigeRules {
        enabled = enabled == null ? true : enabled;
        worldExplorerXp = worldExplorerXp == null ? 2500L : worldExplorerXp;
        territoryMasterXp = territoryMasterXp == null ? 7500L : territoryMasterXp;
        frontierChampionXp = frontierChampionXp == null ? 15000L : frontierChampionXp;
        realmConquerorXp = realmConquerorXp == null ? 30000L : realmConquerorXp;
        if (worldExplorerXp < 0 || territoryMasterXp < 0 || frontierChampionXp < 0 || realmConquerorXp < 0) {
            throw new IllegalArgumentException("Prestige ranks must require zero or more personal post-Unbound FXP");
        }
    }

    long requiredXp(Rank rank) {
        return switch (rank) {
            case WORLD_EXPLORER -> worldExplorerXp;
            case TERRITORY_MASTER -> territoryMasterXp;
            case FRONTIER_CHAMPION -> frontierChampionXp;
            case REALM_CONQUEROR -> realmConquerorXp;
        };
    }
}
