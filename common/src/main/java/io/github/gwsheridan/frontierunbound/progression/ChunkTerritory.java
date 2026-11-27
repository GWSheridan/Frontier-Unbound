package io.github.gwsheridan.frontierunbound.progression;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public record ChunkTerritory(Set<ChunkCell> unlocked) {
    public static final ChunkTerritory BOOTSTRAP = new ChunkTerritory(Set.of());

    public ChunkTerritory {
        unlocked = Set.copyOf(unlocked);
        if (unlocked.size() > ChunkRules.SAVE_LIMIT || unlocked.stream().anyMatch(cell -> !cell.withinWorld())) {
            throw new IllegalArgumentException("Invalid Frontier chunk territory");
        }
    }

    public boolean bootstrap() {
        return unlocked.isEmpty();
    }

    public boolean contains(int originX, int originZ, double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            return false;
        }
        if (bootstrap()) {
            return x >= originX && x < originX + 1 && z >= originZ && z < originZ + 1;
        }
        return unlocked.contains(ChunkCell.at(x, z));
    }

    public boolean neighbours(ChunkCell target, ChunkRules.Adjacency adjacency) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (isNeighbour(dx, dz, adjacency) && unlocked.contains(new ChunkCell(target.x() + dx, target.z() + dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    public ChunkTerritory with(ChunkCell cell) {
        var updated = new HashSet<>(unlocked);
        updated.add(cell);
        return new ChunkTerritory(updated);
    }

    public void validate(ChunkCell origin, ChunkRules rules) {
        if (bootstrap()) {
            return;
        }
        if (!unlocked.contains(origin) || unlocked.size() > rules.maxChunks()) {
            throw new IllegalArgumentException("Chunk territory is missing the origin or exceeds its limit");
        }
        var queued = new ArrayDeque<ChunkCell>();
        var remaining = new HashSet<>(unlocked);
        remaining.remove(origin);
        queued.add(origin);
        while (!queued.isEmpty()) {
            var cell = queued.removeFirst();
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (isNeighbour(dx, dz, rules.adjacency())) {
                        var candidate = new ChunkCell(cell.x() + dx, cell.z() + dz);
                        if (remaining.remove(candidate)) {
                            queued.addLast(candidate);
                        }
                    }
                }
            }
        }
        if (!remaining.isEmpty()) {
            throw new IllegalArgumentException("Chunk territory contains disconnected chunks");
        }
    }

    private static boolean isNeighbour(int dx, int dz, ChunkRules.Adjacency adjacency) {
        int distance = Math.abs(dx) + Math.abs(dz);
        return distance == 1 || distance == 2 && adjacency == ChunkRules.Adjacency.EDGE_OR_CORNER;
    }
}
