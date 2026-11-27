package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import net.minecraft.world.level.border.WorldBorder;

public interface DirectionalBorder {
    static void apply(WorldBorder border, TerritoryBounds bounds) {
        ((DirectionalBorder) border).frontierSetBounds(bounds);
    }

    void frontierSetBounds(TerritoryBounds bounds);
}
