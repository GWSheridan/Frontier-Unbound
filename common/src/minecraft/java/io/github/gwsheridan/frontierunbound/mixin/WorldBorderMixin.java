package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.DirectionalBorder;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import java.util.Objects;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldBorder.class)
abstract class WorldBorderMixin implements DirectionalBorder {
    @Unique private TerritoryBounds frontierBounds;
    @Unique private VoxelShape frontierCollision;

    @Override
    public void frontierSetBounds(TerritoryBounds bounds) {
        if (!Objects.equals(frontierBounds, bounds)) {
            frontierCollision = bounds == null ? null : Shapes.join(Shapes.INFINITY,
                Shapes.box(bounds.minX(), Double.NEGATIVE_INFINITY, bounds.minZ(),
                    bounds.maxX(), Double.POSITIVE_INFINITY, bounds.maxZ()), BooleanOp.ONLY_FIRST);
            frontierBounds = bounds;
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
