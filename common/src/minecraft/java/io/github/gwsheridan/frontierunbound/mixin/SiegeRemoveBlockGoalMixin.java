package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RemoveBlockGoal.class)
abstract class SiegeRemoveBlockGoalMixin {
    @Shadow @Final private Mob removerMob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void frontierStopSiegeEggBreaking(CallbackInfoReturnable<Boolean> result) {
        if (removerMob.level() instanceof ServerLevel level
            && FrontierSiege.protectsBlocks(removerMob, level, removerMob.blockPosition())) {
            result.setReturnValue(false);
        }
    }
}
