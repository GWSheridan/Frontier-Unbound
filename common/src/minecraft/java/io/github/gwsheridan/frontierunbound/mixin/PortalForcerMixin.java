package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierBorder;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PortalForcer.class)
abstract class PortalForcerMixin {
    @Shadow @Final protected ServerLevel level;

    @Inject(method = "createPortal", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/border/WorldBorder;clampToBounds(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"),
        cancellable = true)
    private void frontierPreventFallbackExcavation(BlockPos origin, Direction.Axis axis,
                                                   CallbackInfoReturnable<Optional<BlockUtil.FoundRectangle>> result) {
        if (FrontierBorder.chunks(level.getWorldBorder()) != null) {
            result.setReturnValue(Optional.empty());
        }
    }

    @Inject(method = "canHostFrame", at = @At("HEAD"), cancellable = true)
    private void frontierCheckPortalFootprint(BlockPos origin, BlockPos.MutableBlockPos cursor, Direction direction,
                                              int offset, CallbackInfoReturnable<Boolean> result) {
        if (FrontierBorder.chunks(level.getWorldBorder()) == null) {
            return;
        }
        BlockPos row = origin.relative(direction.getClockWise(), offset);
        for (int width = -1; width <= 2; width++) {
            if (!FrontierServer.permitsInteraction(level, row.relative(direction, width))) {
                result.setReturnValue(false);
                return;
            }
        }
    }
}
