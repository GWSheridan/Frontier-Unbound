package io.github.gwsheridan.frontierunbound.progression;

public record ChunkMap(ChunkTerritory territory, ChunkRules rules) {
    public int size() {
        return territory.unlocked().size();
    }

    public boolean full() {
        return size() >= rules.maxChunks();
    }

    public long cost() {
        return territory.bootstrap() ? rules.bootstrapCost() : rules.cost();
    }

    public Status status(ChunkCell cell, ChunkCell origin) {
        if (territory.unlocked().contains(cell)) {
            return Status.UNLOCKED;
        }
        if (!cell.withinWorld()) {
            return Status.OUTSIDE_WORLD;
        }
        if (full()) {
            return Status.FULL;
        }
        if (territory.bootstrap()) {
            return cell.equals(origin) ? Status.AVAILABLE : Status.NEEDS_ORIGIN;
        }
        return territory.neighbours(cell, rules.adjacency()) ? Status.AVAILABLE : Status.NOT_ADJACENT;
    }

    public enum Status {
        AVAILABLE, UNLOCKED, OUTSIDE_WORLD, FULL, NEEDS_ORIGIN, NOT_ADJACENT
    }
}
