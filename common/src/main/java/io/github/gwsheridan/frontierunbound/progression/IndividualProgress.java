package io.github.gwsheridan.frontierunbound.progression;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class IndividualProgress {
    private static final Entry START = new Entry(0, 0);

    private final boolean enabled;
    private final Map<UUID, Entry> players;

    public IndividualProgress() {
        this(false, Map.of());
    }

    private IndividualProgress(boolean enabled, Map<UUID, Entry> players) {
        this.enabled = enabled;
        this.players = new HashMap<>(Map.copyOf(players));
    }

    public boolean enabled() {
        return enabled;
    }

    IndividualProgress copy() {
        return new IndividualProgress(enabled, players);
    }

    IndividualProgress withMode(boolean enabled) {
        return new IndividualProgress(enabled, players);
    }

    void validate(FrontierSettings settings, Map<UUID, Long> contributions) {
        players.forEach((player, entry) -> {
            if (entry.milestone() >= settings.milestones().size()
                || entry.earned() > contributions.getOrDefault(player, 0L)) {
                throw new IllegalArgumentException("Invalid personal Frontier XP or milestone");
            }
        });
    }

    void credit(UUID player, long credited, FrontierSettings settings) {
        if (!enabled) {
            return;
        }
        var entry = players.getOrDefault(player, START);
        long earned = entry.earned() + credited;
        players.put(player, new Entry(earned, settings.reachMilestone(entry.milestone(), earned)));
    }

    void updateDifficulty(FrontierSettings settings) {
        if (enabled) {
            players.replaceAll((player, entry) -> new Entry(entry.earned(),
                settings.reachMilestone(entry.milestone(), entry.earned())));
        }
    }

    public int reach(UUID player, FrontierSettings settings) {
        int milestone = players.getOrDefault(player, START).milestone();
        return settings.width(settings.milestones().get(milestone));
    }

    public View view(UUID player, FrontierSettings settings) {
        if (!enabled) {
            return null;
        }
        var entry = players.getOrDefault(player, START);
        var next = settings.nextReachMilestone(entry.milestone());
        return new View(entry.earned(), reach(player, settings), settings.reachStage(entry.milestone()),
            next == null ? 0 : settings.width(next), next == null ? 0 : settings.requirement(next));
    }

    record Entry(long earned, int milestone) {
        Entry {
            if (earned < 0 || milestone < 0 || earned == 0 && milestone != 0) {
                throw new IllegalArgumentException("Invalid personal Frontier progression");
            }
        }
    }

    public record View(long earned, int reach, String stage, int nextReach, long nextXp) {
    }
}
