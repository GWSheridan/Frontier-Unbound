package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import net.minecraft.world.level.border.WorldBorder;

public interface FrontierBorder {
    static void apply(WorldBorder border, TerritoryBounds bounds, ChunkBoundary chunks) {
        ((FrontierBorder) border).frontierSetTerritory(bounds, chunks);
    }

    static ChunkBoundary chunks(WorldBorder border) {
        return ((FrontierBorder) border).frontierChunks();
    }

    void frontierSetTerritory(TerritoryBounds bounds, ChunkBoundary chunks);

    ChunkBoundary frontierChunks();
}
