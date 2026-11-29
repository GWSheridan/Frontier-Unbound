package io.github.gwsheridan.frontierunbound.progression;

import java.util.Locale;

public record TerritoryBounds(int minX, int minZ, int maxX, int maxZ) {
    public static final int LIMIT = FrontierSettings.VANILLA_WIDTH / 2;

    public TerritoryBounds {
        if (minX < -LIMIT || minZ < -LIMIT || maxX > LIMIT || maxZ > LIMIT || minX >= maxX || minZ >= maxZ) {
            throw new IllegalArgumentException("Invalid directional territory bounds");
        }
    }

    public static TerritoryBounds start(WorldProgress.Origin origin, int width) {
        int x = Math.clamp(origin.x() - (width - 1) / 2, -LIMIT, LIMIT - width);
        int z = Math.clamp(origin.z() - (width - 1) / 2, -LIMIT, LIMIT - width);
        return new TerritoryBounds(x, z, x + width, z + width);
    }

    public int width() {
        return maxX - minX;
    }

    public int depth() {
        return maxZ - minZ;
    }

    public boolean contains(double x, double z) {
        return x >= minX && x < maxX && z >= minZ && z < maxZ;
    }

    long overlapArea(int left, int top, int right, int bottom) {
        return (long) Math.max(0, Math.min(maxX, right) - Math.max(minX, left))
            * Math.max(0, Math.min(maxZ, bottom) - Math.max(minZ, top));
    }

    public TerritoryBounds expand(Edge edge, int blocks) {
        return switch (edge) {
            case NORTH -> new TerritoryBounds(minX, Math.max(-LIMIT, minZ - blocks), maxX, maxZ);
            case EAST -> new TerritoryBounds(minX, minZ, Math.min(LIMIT, maxX + blocks), maxZ);
            case SOUTH -> new TerritoryBounds(minX, minZ, maxX, Math.min(LIMIT, maxZ + blocks));
            case WEST -> new TerritoryBounds(Math.max(-LIMIT, minX - blocks), minZ, maxX, maxZ);
        };
    }

    public enum Edge {
        NORTH, EAST, SOUTH, WEST;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
