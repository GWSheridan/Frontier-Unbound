package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.DimensionOverview;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FrontierDimensionTravel {
    private static final int SEARCH_RADIUS = 8;
    private static final int VERTICAL_RADIUS = 6;
    private final MinecraftServer server;
    private final Map<UUID, Integer> lastNotice = new HashMap<>();

    FrontierDimensionTravel(MinecraftServer server) {
        this.server = server;
    }

    static String id(ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    static boolean active(WorldProgress progress) {
        return progress != null && progress.settings().dimensions().enabled();
    }

    List<DimensionOverview> overview(WorldProgress progress) {
        if (!active(progress)) {
            return List.of();
        }
        return StreamSupport.stream(server.getAllLevels().spliterator(), false).map(FrontierDimensionTravel::id)
            .filter(id -> !DimensionRules.OVERWORLD.equals(id) && id.length() <= 256)
            .sorted(Comparator.comparingInt((String id) -> DimensionRules.NETHER.equals(id) ? 0
                : DimensionRules.END.equals(id) ? 1 : 2).thenComparing(Comparator.naturalOrder()))
            .limit(DimensionRules.MAX_DIMENSIONS).map(id -> DimensionOverview.from(id, progress)).toList();
    }

    void applyBorders(WorldProgress progress) {
        if (active(progress)) {
            server.getAllLevels().forEach(level -> applyBorder(progress, level));
        }
    }

    void applyBorder(WorldProgress progress, ServerLevel level) {
        String dimension = id(level);
        var state = progress.dimension(dimension);
        if (state == null) {
            return;
        }
        var bounds = state.bounds(progress.settings().dimensions().rule(dimension));
        var border = level.getWorldBorder();
        double centerX = (bounds.minX() + bounds.maxX()) / 2.0;
        double centerZ = (bounds.minZ() + bounds.maxZ()) / 2.0;
        if (border.getCenterX() != centerX || border.getCenterZ() != centerZ) {
            border.setCenter(centerX, centerZ);
        }
        if (border.getSize() != bounds.width()) {
            border.setSize(bounds.width());
        }
    }

    static boolean inside(WorldProgress progress, ServerLevel level, double x, double z) {
        String dimension = id(level);
        if (!progress.canEnter(dimension)) {
            return false;
        }
        var state = progress.dimension(dimension);
        return state == null || state.bounds(progress.settings().dimensions().rule(dimension)).contains(x, z);
    }

    static Vec3 destination(ServerPlayer player, TeleportTransition transition) {
        Vec3 position = transition.position();
        var relative = transition.relatives();
        return position.add(relative.contains(Relative.X) ? player.getX() : 0,
            relative.contains(Relative.Y) ? player.getY() : 0, relative.contains(Relative.Z) ? player.getZ() : 0);
    }

    boolean checkEntry(WorldProgress progress, ServerPlayer player, ServerLevel target) {
        String dimension = id(target);
        if (progress.canEnter(dimension)) {
            return true;
        }
        var rule = progress.settings().dimensions().rule(dimension);
        notice(player, "locked", Component.translatable("frontierunbound.dimensions.entry", rule.entryXp()));
        return false;
    }

    TeleportTransition validatePortal(WorldProgress progress, ServerPlayer player, ServerLevel intended,
                                     TeleportTransition transition) {
        ServerLevel target = transition == null ? intended : transition.newLevel();
        if (target == null || !checkEntry(progress, player, target)) {
            return null;
        }
        if (transition != null) {
            Vec3 requested = destination(player, transition);
            if (permitsArrival(progress, target, requested) && safe(target, requested, player)) {
                return transition;
            }
            BlockPos start = BlockPos.containing(requested);
            if (target.isInWorldBounds(start) && (permitsArrival(progress, target, requested) || target.hasChunkAt(start))) {
                target.getChunk(start);
                Vec3 nearby = findSafe(target, requested, player, p -> permitsArrival(progress, target, p));
                if (nearby != null) {
                    var relative = new java.util.HashSet<>(transition.relatives());
                    relative.removeAll(Relative.DELTA);
                    relative.removeAll(Set.of(Relative.X, Relative.Y, Relative.Z));
                    return new TeleportTransition(target, nearby, Vec3.ZERO, transition.yRot(), transition.xRot(),
                        transition.missingRespawnBlock(), transition.asPassenger(), Set.copyOf(relative), transition.postTeleportTransition());
                }
            }
        }
        if (target == server.overworld() || intended == server.overworld()) {
            var fallback = returnRoute(progress, player);
            if (fallback != null) {
                notice(player, "fallback", Component.translatable("frontierunbound.dimensions.return_detail"));
                return fallback;
            }
        }
        notice(player, "unsafe", Component.translatable("frontierunbound.dimensions.unsafe_detail"));
        return null;
    }

    boolean permitsArrival(WorldProgress progress, ServerLevel target, Vec3 destination) {
        double x = destination.x;
        double z = destination.z;
        if (!Double.isFinite(x) || !Double.isFinite(destination.y) || !Double.isFinite(z)
            || !target.isInWorldBounds(BlockPos.containing(destination)) || !inside(progress, target, x, z)) {
            return false;
        }
        if (target == server.overworld()) {
            return target.getWorldBorder().isWithinBounds(x, z);
        }
        String dimension = id(target);
        var rule = progress.settings().dimensions().rule(dimension);
        if (rule != null && progress.dimension(dimension) == null && target.dimension() == Level.END) {
            var arena = TerritoryBounds.start(new WorldProgress.Origin(0, 0, 0), rule.steps().getFirst().width());
            return arena.contains(x, z);
        }
        return true;
    }

    TeleportTransition returnRoute(WorldProgress progress, ServerPlayer player) {
        ServerLevel overworld = server.overworld();
        var origin = progress.origin();
        BlockPos column = new BlockPos(origin.x(), origin.y(), origin.z());
        if (!overworld.isInWorldBounds(column)) {
            return null;
        }
        overworld.getChunk(column);
        Predicate<Vec3> inside = p -> permitsArrival(progress, overworld, p);
        Vec3 position = findSafe(overworld, Vec3.atBottomCenterOf(column), player, inside);
        if (position == null) {
            BlockPos surface = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            position = findSafe(overworld, Vec3.atBottomCenterOf(surface), player, inside);
        }
        return position == null ? null : new TeleportTransition(overworld, position, Vec3.ZERO,
            player.getYRot(), player.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET);
    }

    private static Vec3 findSafe(ServerLevel level, Vec3 anchor, ServerPlayer player, Predicate<Vec3> inside) {
        BlockPos origin = BlockPos.containing(anchor);
        for (BlockPos column : BlockPos.spiralAround(origin, SEARCH_RADIUS, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(column)) {
                continue;
            }
            for (int offset = 0; offset <= VERTICAL_RADIUS * 2; offset++) {
                int dy = offset % 2 == 0 ? offset / 2 : -(offset + 1) / 2;
                Vec3 candidate = Vec3.atBottomCenterOf(column.offset(0, dy, 0));
                if (inside.test(candidate) && safe(level, candidate, player)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    static boolean safe(ServerLevel level, Vec3 position, ServerPlayer player) {
        BlockPos feet = BlockPos.containing(position);
        if (!level.isInWorldBounds(feet.above()) || !level.isInWorldBounds(feet.below())) {
            return false;
        }
        var floor = level.getBlockState(feet.below());
        if (!floor.getFluidState().isEmpty() || !floor.isFaceSturdy(level, feet.below(), Direction.UP)
            || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS) || floor.is(Blocks.CAMPFIRE)
            || floor.is(Blocks.SOUL_CAMPFIRE)) {
            return false;
        }
        for (BlockPos pos : List.of(feet, feet.above())) {
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.SWEET_BERRY_BUSH)) {
                return false;
            }
        }
        var box = new AABB(position.x - 0.3, position.y, position.z - 0.3,
            position.x + 0.3, position.y + 1.8, position.z + 0.3);
        return level.noBlockCollision(player, box) && !level.containsAnyLiquid(box)
            && level.getWorldBorder().isWithinBounds(box);
    }

    void removePlayer(ServerPlayer player) {
        lastNotice.remove(player.getUUID());
    }

    private void notice(ServerPlayer player, String key, Component detail) {
        int tick = server.getTickCount();
        Integer previous = lastNotice.get(player.getUUID());
        if (previous != null && tick - previous < 60) {
            return;
        }
        lastNotice.put(player.getUUID(), tick);
        player.sendOverlayMessage(Component.translatableWithFallback(FrontierNotice.MESSAGE, "%s · %s",
            Component.translatable("frontierunbound.dimensions.notice." + key), detail));
    }
}
