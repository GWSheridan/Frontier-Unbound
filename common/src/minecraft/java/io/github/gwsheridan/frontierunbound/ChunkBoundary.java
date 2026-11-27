package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.ChunkTerritory;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public record ChunkBoundary(int originX, int originZ, ChunkTerritory territory) {
    public TerritoryBounds bootstrapBounds() {
        return territory.bootstrap() ? new TerritoryBounds(originX, originZ, originX + 1, originZ + 1) : null;
    }

    public boolean permits(double x, double z) {
        return territory.contains(originX, originZ, x, z);
    }

    public boolean permits(AABB box) {
        if (territory.bootstrap()) {
            return permits(box.minX, box.minZ) && permits(Math.nextDown(box.maxX), Math.nextDown(box.maxZ));
        }
        int firstX = ChunkCell.index(box.minX);
        int firstZ = ChunkCell.index(box.minZ);
        int lastX = ChunkCell.index(Math.nextDown(box.maxX));
        int lastZ = ChunkCell.index(Math.nextDown(box.maxZ));
        if (((long) lastX - firstX + 1) * ((long) lastZ - firstZ + 1) > territory.unlocked().size()) {
            return false;
        }
        for (int z = firstZ; z <= lastZ; z++) {
            for (int x = firstX; x <= lastX; x++) {
                if (!territory.unlocked().contains(new ChunkCell(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    public List<VoxelShape> collisions(AABB sweptBox, int sourceX, int sourceZ) {
        // Limit each movement query to the neighbourhood of the moving entity. Teleports are checked separately.
        int firstX = Math.max(sourceX - 8, ChunkCell.index(sweptBox.minX));
        int firstZ = Math.max(sourceZ - 8, ChunkCell.index(sweptBox.minZ));
        int lastX = Math.min(sourceX + 8, ChunkCell.index(Math.nextDown(sweptBox.maxX)));
        int lastZ = Math.min(sourceZ + 8, ChunkCell.index(Math.nextDown(sweptBox.maxZ)));
        var collisions = new ArrayList<VoxelShape>();
        for (int z = firstZ; z <= lastZ; z++) {
            for (int x = firstX; x <= lastX; x++) {
                if (!territory.unlocked().contains(new ChunkCell(x, z))) {
                    int blockX = x * ChunkCell.SIZE;
                    int blockZ = z * ChunkCell.SIZE;
                    collisions.add(Shapes.box(blockX, Double.NEGATIVE_INFINITY, blockZ,
                        blockX + ChunkCell.SIZE, Double.POSITIVE_INFINITY, blockZ + ChunkCell.SIZE));
                }
            }
        }
        return collisions;
    }
}
