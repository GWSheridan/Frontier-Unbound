package io.github.gwsheridan.frontierunbound.progression;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PrestigeProgress {
    private static final Entry EMPTY = new Entry(0, null);
    private final Map<UUID, Entry> players;

    PrestigeProgress() {
        this(Map.of());
    }

    private PrestigeProgress(Map<UUID, Entry> players) {
        this.players = new HashMap<>(Map.copyOf(players));
    }

    PrestigeProgress copy() {
        return new PrestigeProgress(players);
    }

    void validate(Map<UUID, Long> contributions, boolean completed) {
        if (!completed && !players.isEmpty()) {
            throw new IllegalArgumentException("Prestige progress requires a completed Frontier campaign");
        }
        players.forEach((player, entry) -> {
            if (entry.earned() > contributions.getOrDefault(player, 0L)) {
                throw new IllegalArgumentException("Prestige FXP exceeds the player's lifetime contribution");
            }
        });
    }

    void credit(UUID player, long amount) {
        var previous = players.getOrDefault(player, EMPTY);
        players.put(player, new Entry(previous.earned() + amount, previous.rank()));
    }

    void claimWorldExplorer(UUID player, PrestigeRules rules, boolean completed) {
        var view = view(player, rules, completed);
        switch (view.status()) {
            case DISABLED -> throw new IllegalStateException("Prestige is disabled in this world.");
            case NEEDS_UNBOUND -> throw new IllegalStateException("Reach the world's final stage first.");
            case COLLECTING -> throw new IllegalStateException("Earn more personal post-Unbound FXP.");
            case CLAIMED -> throw new IllegalStateException("You already earned World Explorer.");
            case READY -> players.put(player, new Entry(view.earned(), Rank.WORLD_EXPLORER));
        }
    }

    public boolean hasWorldExplorer(UUID player) {
        return players.getOrDefault(player, EMPTY).rank() == Rank.WORLD_EXPLORER;
    }

    View view(UUID player, PrestigeRules rules, boolean completed) {
        var entry = players.getOrDefault(player, EMPTY);
        Status status;
        if (entry.rank() == Rank.WORLD_EXPLORER) {
            status = Status.CLAIMED;
        } else if (!rules.enabled()) {
            status = Status.DISABLED;
        } else if (!completed) {
            status = Status.NEEDS_UNBOUND;
        } else {
            status = entry.earned() < rules.worldExplorerXp() ? Status.COLLECTING : Status.READY;
        }
        return new View(status, entry.earned(), rules.worldExplorerXp());
    }

    private record Entry(long earned, Rank rank) {
        Entry {
            if (earned < 0) {
                throw new IllegalArgumentException("Invalid saved Prestige XP");
            }
        }
    }

    private enum Rank {
        WORLD_EXPLORER
    }

    public enum Status {
        DISABLED, NEEDS_UNBOUND, COLLECTING, READY, CLAIMED
    }

    public record View(Status status, long earned, long required) {
    }
}
