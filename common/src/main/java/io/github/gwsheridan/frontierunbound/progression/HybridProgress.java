package io.github.gwsheridan.frontierunbound.progression;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HybridProgress {
    private static final Entry START = new Entry(0, Set.of());

    private final boolean enabled;
    private final Map<UUID, Entry> players;

    public HybridProgress() {
        this(false, Map.of());
    }

    private HybridProgress(boolean enabled, Map<UUID, Entry> players) {
        this.enabled = enabled;
        this.players = new HashMap<>(Map.copyOf(players));
    }

    public boolean enabled() {
        return enabled;
    }

    HybridProgress copy() {
        return withMode(enabled);
    }

    HybridProgress withMode(boolean enabled) {
        return new HybridProgress(enabled, players);
    }

    void validate(Map<UUID, Long> contributions) {
        players.forEach((player, entry) -> {
            if (entry.earned() > contributions.getOrDefault(player, 0L)) {
                throw new IllegalArgumentException("Invalid saved Hybrid contribution");
            }
        });
    }

    void credit(UUID player, long credited) {
        if (enabled) {
            var before = players.getOrDefault(player, START);
            players.put(player, new Entry(before.earned() + credited, before.claimed()));
        }
    }

    void claim(UUID player, Reward reward) {
        if (!enabled) {
            throw new IllegalStateException("Hybrid Progression is disabled in this world.");
        }
        var before = players.getOrDefault(player, START);
        if (before.claimed().contains(reward)) {
            throw new IllegalStateException("You already claimed this Hybrid reward.");
        }
        if (before.earned() < reward.requirement()) {
            throw new IllegalStateException("Earn " + reward.requirement() + " Hybrid FXP before claiming this reward.");
        }
        var claimed = EnumSet.of(reward);
        claimed.addAll(before.claimed());
        players.put(player, new Entry(before.earned(), claimed));
    }

    public boolean activeReward(UUID player, Reward reward) {
        return enabled && players.getOrDefault(player, START).claimed().contains(reward);
    }

    public View view(UUID player) {
        if (!enabled) {
            return null;
        }
        var entry = players.getOrDefault(player, START);
        return new View(entry.earned(), entry.claimed().stream().mapToInt(Reward::bit).reduce(0, (a, b) -> a | b));
    }

    public enum Reward {
        SURE_FOOTING(50, 1, 0.75f),
        FRONTIER_GRIT(250, 2, 0.90f),
        TRAIL_ENDURANCE(800, 4, 0.85f);

        public static final List<Reward> ALL = List.of(values());
        public static final int ALL_BITS = ALL.stream().mapToInt(Reward::bit).reduce(0, (a, b) -> a | b);

        private final long requirement;
        private final int bit;
        private final float factor;

        Reward(long requirement, int bit, float factor) {
            this.requirement = requirement;
            this.bit = bit;
            this.factor = factor;
        }

        public long requirement() {
            return requirement;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int bit() {
            return bit;
        }

        public float apply(float value) {
            return value * factor;
        }
    }

    public record View(long earned, int claimMask) {
        public boolean claimed(Reward reward) {
            return (claimMask & reward.bit()) != 0;
        }

        public boolean claimable(Reward reward) {
            return earned >= reward.requirement() && !claimed(reward);
        }
    }

    private record Entry(long earned, Set<Reward> claimed) {
        Entry {
            claimed = Set.copyOf(claimed);
            if (earned < 0 || claimed.stream().anyMatch(reward -> reward.requirement() > earned)) {
                throw new IllegalArgumentException("Invalid saved Hybrid rewards");
            }
        }
    }
}
