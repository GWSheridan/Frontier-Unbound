package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmlandBlock.class)
abstract class SiegeFarmlandMixin {
    @Inject(method = "turnToBaseBlock", at = @At("HEAD"), cancellable = true)
    private void frontierKeepSiegeFarmland(Entity entity, BlockState state, Level level, BlockPos pos,
                                           CallbackInfo callback) {
        if (entity instanceof FrontierGuardian
            || level instanceof ServerLevel serverLevel && FrontierSiege.protectsBlocks(entity, serverLevel, pos)) {
            callback.cancel();
        }
    }
}
