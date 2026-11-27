package io.github.gwsheridan.frontierunbound.progression;

import java.util.Objects;

public record ChunkRules(long bootstrapCost, long cost, int maxChunks, Adjacency adjacency) {
    public static final int SAVE_LIMIT = 4096;
    public static final ChunkRules DEFAULT = new ChunkRules(2, 6, 1024, Adjacency.EDGE);

    public ChunkRules {
        if (bootstrapCost < 1 || cost < 1 || maxChunks < 1 || maxChunks > SAVE_LIMIT) {
            throw new IllegalArgumentException("Chunk costs must be positive and maxChunks must be between 1 and " + SAVE_LIMIT);
        }
        Objects.requireNonNull(adjacency, "Chunk adjacency is required");
    }

    public enum Adjacency {
        EDGE, EDGE_OR_CORNER
    }
}
