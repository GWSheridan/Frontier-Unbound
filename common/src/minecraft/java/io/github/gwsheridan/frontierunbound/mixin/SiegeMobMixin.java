package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class SiegeMobMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void frontierTargetOnlyDefenders(LivingEntity target, CallbackInfo callback) {
        if (!FrontierSiege.canTarget((Mob) (Object) this, target)) {
            callback.cancel();
        }
    }
}
