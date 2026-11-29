package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.ChunkBoundary;
import io.github.gwsheridan.frontierunbound.FrontierBorder;
import io.github.gwsheridan.frontierunbound.TeamBoundary;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import java.util.Objects;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldBorder.class)
abstract class WorldBorderMixin implements FrontierBorder {
    @Unique private TerritoryBounds frontierBounds;
    @Unique private VoxelShape frontierCollision;
    @Unique private ChunkBoundary frontierChunkBoundary;
    @Unique private TeamBoundary frontierClientTeamBoundary;

    @Override
    public void frontierSetClientTeam(TerritoryBounds bounds) {
        if (bounds == null) {
            frontierClientTeamBoundary = null;
        } else if (frontierClientTeamBoundary == null || !frontierClientTeamBoundary.bounds().equals(bounds)) {
            frontierClientTeamBoundary = new TeamBoundary(bounds);
        }
    }

    @Override
    public TeamBoundary frontierClientTeam() {
        return frontierClientTeamBoundary;
    }

    @Override
    public void frontierSetTerritory(TerritoryBounds bounds, ChunkBoundary chunks) {
        frontierChunkBoundary = chunks;
        if (!Objects.equals(frontierBounds, bounds)) {
            frontierCollision = bounds == null ? null : Shapes.join(Shapes.INFINITY,
                Shapes.box(bounds.minX(), Double.NEGATIVE_INFINITY, bounds.minZ(),
                    bounds.maxX(), Double.POSITIVE_INFINITY, bounds.maxZ()), BooleanOp.ONLY_FIRST);
            frontierBounds = bounds;
        }
    }

    @Override
    public ChunkBoundary frontierChunks() {
        return frontierChunkBoundary;
    }

    @Inject(method = "isWithinBounds(DDD)Z", at = @At("HEAD"), cancellable = true)
    private void frontierChunkPosition(double x, double z, double margin, CallbackInfoReturnable<Boolean> result) {
        if (frontierChunkBoundary != null && !frontierChunkBoundary.territory().bootstrap()) {
            result.setReturnValue(frontierChunkBoundary.permits(x, z));
        }
    }

    @Inject(method = "isWithinBounds(Lnet/minecraft/world/phys/AABB;)Z", at = @At("HEAD"), cancellable = true)
    private void frontierChunkBox(AABB box, CallbackInfoReturnable<Boolean> result) {
        if (frontierChunkBoundary != null) {
            result.setReturnValue(frontierChunkBoundary.permits(box));
        }
    }

    @Inject(method = "getMinX(F)D", at = @At("HEAD"), cancellable = true)
    private void frontierMinX(float partialTick, CallbackInfoReturnable<Double> result) {
        if (frontierBounds != null) {
            result.setReturnValue((double) frontierBounds.minX());
        }
    }

    @Inject(method = "getMaxX(F)D", at = @At("HEAD"), cancellable = true)
    private void frontierMaxX(float partialTick, CallbackInfoReturnable<Double> result) {
        if (frontierBounds != null) {
            result.setReturnValue((double) frontierBounds.maxX());
        }
    }

    @Inject(method = "getMinZ(F)D", at = @At("HEAD"), cancellable = true)
    private void frontierMinZ(float partialTick, CallbackInfoReturnable<Double> result) {
        if (frontierBounds != null) {
            result.setReturnValue((double) frontierBounds.minZ());
        }
    }

    @Inject(method = "getMaxZ(F)D", at = @At("HEAD"), cancellable = true)
    private void frontierMaxZ(float partialTick, CallbackInfoReturnable<Double> result) {
        if (frontierBounds != null) {
            result.setReturnValue((double) frontierBounds.maxZ());
        }
    }

    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void frontierCollision(CallbackInfoReturnable<VoxelShape> result) {
        if (frontierCollision != null) {
            result.setReturnValue(frontierCollision);
        }
    }
}
