package io.github.gwsheridan.frontierunbound.progression;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class WorldProgress {
    public static final int VERSION = 1;

    private final int version;
    private FrontierSettings settings;
    private final Origin origin;
    private long earnedXp;
    private long spendableXp;
    private int milestone;
    private final Map<UUID, Long> contributions;
    private final Set<String> claims;
    private final Map<String, Set<Long>> placedBlocks;

    WorldProgress(int version, FrontierSettings settings, Origin origin, long earnedXp, long spendableXp,
                  int milestone, Map<UUID, Long> contributions, Set<String> claims,
                  Map<String, Set<Long>> placedBlocks) {
        this.version = version;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.origin = Objects.requireNonNull(origin, "origin");
        if (version != VERSION || earnedXp < 0 || spendableXp < 0 || spendableXp > earnedXp
            || milestone < 0 || milestone >= settings.milestones().size()) {
            throw new IllegalArgumentException("Invalid Frontier progression data");
        }
        this.earnedXp = earnedXp;
        this.spendableXp = spendableXp;
        this.milestone = milestone;
        this.contributions = new HashMap<>(contributions);
        this.claims = new HashSet<>(claims);
        this.placedBlocks = new HashMap<>();
        placedBlocks.forEach((dimension, positions) -> this.placedBlocks.put(dimension, new HashSet<>(positions)));
        if (this.contributions.values().stream().anyMatch(value -> value == null || value < 0 || value > earnedXp)
            || this.claims.contains(null)) {
            throw new IllegalArgumentException("Invalid Frontier contribution or reward claim");
        }
    }

    public static WorldProgress start(FrontierSettings settings, Origin origin) {
        return new WorldProgress(VERSION, settings, origin, 0, 0, 0, Map.of(), Set.of(), Map.of());
    }

    public FrontierSettings settings() {
        return settings;
    }

    public Origin origin() {
        return origin;
    }

    public long earnedXp() {
        return earnedXp;
    }

    public long spendableXp() {
        return spendableXp;
    }

    public Map<UUID, Long> contributions() {
        return Map.copyOf(contributions);
    }

    public long contribution(UUID player) {
        return contributions.getOrDefault(player, 0L);
    }

    public int milestone() {
        return milestone;
    }

    public int width() {
        return settings.width(settings.milestones().get(milestone));
    }

    public FrontierSettings.Milestone stage() {
        for (int index = milestone; index >= 0; index--) {
            var candidate = settings.milestones().get(index);
            if (candidate.stage() != null) {
                return candidate;
            }
        }
        throw new IllegalStateException("Missing origin stage");
    }

    public boolean claim(String key) {
        return claims.add(Objects.requireNonNull(key, "key"));
    }

    public boolean trackPlacement(String dimension, long position) {
        return placedBlocks.computeIfAbsent(dimension, ignored -> new HashSet<>()).add(position);
    }

    public boolean removePlacement(String dimension, long position) {
        Set<Long> positions = placedBlocks.get(dimension);
        if (positions == null || !positions.remove(position)) {
            return false;
        }
        if (positions.isEmpty()) {
            placedBlocks.remove(dimension);
        }
        return true;
    }

    public long award(UUID player, long amount) {
        if (amount <= 0) {
            return 0;
        }
        long credited = Math.min(Long.MAX_VALUE - earnedXp, amount);
        earnedXp += credited;
        spendableXp = Math.min(earnedXp, spendableXp + credited);
        if (player != null && credited > 0) {
            contributions.merge(player, credited, Long::sum);
        }
        advance();
        return credited;
    }

    public boolean spend(long amount) {
        if (amount <= 0 || amount > spendableXp) {
            return false;
        }
        spendableXp -= amount;
        return true;
    }

    public void changeDifficulty(Difficulty selected, boolean confirmed) {
        if (settings.difficulty() == selected) {
            return;
        }
        if (settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT
            || (settings.difficultyLock() == FrontierSettings.LockMode.SOFT && !confirmed)) {
            throw new IllegalStateException("The saved world difficulty is locked");
        }
        settings = settings.withDifficulty(selected);
        advance();
    }

    private void advance() {
        var milestones = settings.milestones();
        while (milestone + 1 < milestones.size() && earnedXp >= settings.requirement(milestones.get(milestone + 1))) {
            milestone++;
        }
    }

    public record Origin(int x, int y, int z) {
        public Origin {
            if (Math.abs((long) x) > 29_999_983 || Math.abs((long) z) > 29_999_983 || y < -2048 || y > 2047) {
                throw new IllegalArgumentException("Invalid Frontier origin");
            }
        }
    }
}
