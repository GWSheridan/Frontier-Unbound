package io.github.gwsheridan.frontierunbound.progression;

public record ChunkCell(int x, int z) {
    public static final int SIZE = 16;
    private static final int LIMIT = TerritoryBounds.LIMIT / SIZE;

    public static ChunkCell at(double x, double z) {
        return new ChunkCell(index(x), index(z));
    }

    public static int index(double block) {
        return Math.floorDiv((int) Math.floor(block), SIZE);
    }

    public boolean withinWorld() {
        return x >= -LIMIT && x < LIMIT && z >= -LIMIT && z < LIMIT;
    }
}
