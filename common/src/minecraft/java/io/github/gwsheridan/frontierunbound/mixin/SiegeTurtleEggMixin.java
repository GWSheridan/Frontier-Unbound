package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.TurtleEggBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TurtleEggBlock.class)
abstract class SiegeTurtleEggMixin {
    @Inject(method = "canDestroyEgg", at = @At("HEAD"), cancellable = true)
    private void frontierKeepSiegeEgg(ServerLevel level, BlockPos pos, Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof FrontierGuardian || FrontierSiege.protectsBlocks(entity, level, pos)) {
            result.setReturnValue(false);
        }
    }
}
