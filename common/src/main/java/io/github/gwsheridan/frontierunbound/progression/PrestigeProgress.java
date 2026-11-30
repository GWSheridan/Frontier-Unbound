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

    void claim(UUID player, Rank requested, PrestigeRules rules, boolean completed) {
        var view = view(player, rules, completed);
        if (requested != view.rank()) {
            if (hasRank(player, requested)) {
                throw new IllegalStateException("You already earned " + requested.displayName() + ".");
            }
            throw new IllegalStateException("Claim " + view.rank().displayName() + " first.");
        }
        switch (view.status()) {
            case DISABLED -> throw new IllegalStateException("Prestige is disabled in this world.");
            case NEEDS_UNBOUND -> throw new IllegalStateException("Reach the world's final stage first.");
            case COLLECTING -> throw new IllegalStateException("Earn more personal post-Unbound FXP.");
            case CLAIMED -> throw new IllegalStateException("You already earned " + view.rank().displayName() + ".");
            case READY -> players.put(player, new Entry(view.earned(), view.rank()));
        }
    }

    boolean hasRank(UUID player, Rank rank) {
        Rank earned = players.getOrDefault(player, EMPTY).rank();
        return earned != null && earned.ordinal() >= rank.ordinal();
    }

    View view(UUID player, PrestigeRules rules, boolean completed) {
        var entry = players.getOrDefault(player, EMPTY);
        Rank rank = entry.rank() == null ? Rank.WORLD_EXPLORER : entry.rank().next();
        if (rank == null) {
            return new View(entry.rank(), Status.CLAIMED, entry.earned(), rules.requiredXp(entry.rank()));
        }
        long required = rules.requiredXp(rank);
        Status status;
        if (!rules.enabled()) {
            status = Status.DISABLED;
        } else if (!completed) {
            status = Status.NEEDS_UNBOUND;
        } else {
            status = entry.earned() < required ? Status.COLLECTING : Status.READY;
        }
        return new View(rank, status, entry.earned(), required);
    }

    private record Entry(long earned, Rank rank) {
        Entry {
            if (earned < 0) {
                throw new IllegalArgumentException("Invalid saved Prestige XP");
            }
        }
    }

    public enum Rank {
        WORLD_EXPLORER("world_explorer", "World Explorer"),
        TERRITORY_MASTER("territory_master", "Territory Master"),
        FRONTIER_CHAMPION("frontier_champion", "Frontier Champion"),
        REALM_CONQUEROR("realm_conqueror", "Realm Conqueror"),
        WORLD_ARCHITECT("world_architect", "World Architect"),
        ASCENDANT("ascendant", "Ascendant"),
        ETERNAL_PIONEER("eternal_pioneer", "Eternal Pioneer");

        private static final Rank[] ORDER = values();
        private final String id;
        private final String displayName;

        Rank(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String id() {
            return id;
        }

        public String displayName() {
            return displayName;
        }

        public Rank next() {
            return ordinal() + 1 < ORDER.length ? ORDER[ordinal() + 1] : null;
        }

        private Rank previous() {
            return ordinal() > 0 ? ORDER[ordinal() - 1] : null;
        }
    }

    public enum Status {
        DISABLED, NEEDS_UNBOUND, COLLECTING, READY, CLAIMED
    }

    public record View(Rank rank, Status status, long earned, long required) {
        public Rank earnedRank() {
            return status == Status.CLAIMED ? rank : rank.previous();
        }
    }
}
