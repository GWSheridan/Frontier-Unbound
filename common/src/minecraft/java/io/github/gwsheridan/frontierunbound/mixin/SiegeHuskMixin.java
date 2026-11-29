package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.world.entity.monster.zombie.Husk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Husk.class)
abstract class SiegeHuskMixin {
    @Inject(method = "convertsInWater", at = @At("HEAD"), cancellable = true)
    private void frontierKeepSiegeHusk(CallbackInfoReturnable<Boolean> result) {
        if (FrontierSiege.isMob((Husk) (Object) this)) {
            result.setReturnValue(false);
        }
    }
}
