package io.github.gwsheridan.frontierunbound.progression;

import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Rank;

public record PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp,
                            Long frontierChampionXp, Long realmConquerorXp, Long worldArchitectXp,
                            Long ascendantXp, Long eternalPioneerXp) {
    public static final PrestigeRules DEFAULT = new PrestigeRules(null, null, null, null, null, null, null, null);

    public PrestigeRules(Boolean enabled, Long worldExplorerXp) {
        this(enabled, worldExplorerXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp, Long frontierChampionXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, frontierChampionXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp,
                         Long frontierChampionXp, Long realmConquerorXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, frontierChampionXp, realmConquerorXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp,
                         Long frontierChampionXp, Long realmConquerorXp, Long worldArchitectXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, frontierChampionXp, realmConquerorXp, worldArchitectXp, null);
    }

    public PrestigeRules(Boolean enabled, Long worldExplorerXp, Long territoryMasterXp,
                         Long frontierChampionXp, Long realmConquerorXp, Long worldArchitectXp, Long ascendantXp) {
        this(enabled, worldExplorerXp, territoryMasterXp, frontierChampionXp, realmConquerorXp,
            worldArchitectXp, ascendantXp, null);
    }

    public PrestigeRules {
        enabled = enabled == null ? true : enabled;
        worldExplorerXp = worldExplorerXp == null ? 2500L : worldExplorerXp;
        territoryMasterXp = territoryMasterXp == null ? 7500L : territoryMasterXp;
        frontierChampionXp = frontierChampionXp == null ? 15000L : frontierChampionXp;
        realmConquerorXp = realmConquerorXp == null ? 30000L : realmConquerorXp;
        worldArchitectXp = worldArchitectXp == null ? 50000L : worldArchitectXp;
        ascendantXp = ascendantXp == null ? 75000L : ascendantXp;
        eternalPioneerXp = eternalPioneerXp == null ? 100000L : eternalPioneerXp;
        if (worldExplorerXp < 0 || territoryMasterXp < 0 || frontierChampionXp < 0
            || realmConquerorXp < 0 || worldArchitectXp < 0 || ascendantXp < 0 || eternalPioneerXp < 0) {
            throw new IllegalArgumentException("Prestige ranks must require zero or more personal post-Unbound FXP");
        }
    }

    long requiredXp(Rank rank) {
        return switch (rank) {
            case WORLD_EXPLORER -> worldExplorerXp;
            case TERRITORY_MASTER -> territoryMasterXp;
            case FRONTIER_CHAMPION -> frontierChampionXp;
            case REALM_CONQUEROR -> realmConquerorXp;
            case WORLD_ARCHITECT -> worldArchitectXp;
            case ASCENDANT -> ascendantXp;
            case ETERNAL_PIONEER -> eternalPioneerXp;
        };
    }
}
