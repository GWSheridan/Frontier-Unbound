package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public record ReachBoundary(TerritoryBounds bounds, VoxelShape collision) {
    public ReachBoundary(TerritoryBounds bounds) {
        this(bounds, Shapes.join(Shapes.INFINITY, Shapes.box(bounds.minX(), Double.NEGATIVE_INFINITY, bounds.minZ(),
            bounds.maxX(), Double.POSITIVE_INFINITY, bounds.maxZ()), BooleanOp.ONLY_FIRST));
    }
}
