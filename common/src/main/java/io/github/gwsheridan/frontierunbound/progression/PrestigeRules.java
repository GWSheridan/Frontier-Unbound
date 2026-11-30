package io.github.gwsheridan.frontierunbound.progression;

public record PrestigeRules(Boolean enabled, Long worldExplorerXp) {
    public static final PrestigeRules DEFAULT = new PrestigeRules(true, 2500L);

    public PrestigeRules {
        enabled = enabled == null ? true : enabled;
        worldExplorerXp = worldExplorerXp == null ? 2500L : worldExplorerXp;
        if (worldExplorerXp < 0) {
            throw new IllegalArgumentException("World Explorer must require zero or more personal post-Unbound FXP");
        }
    }
}
