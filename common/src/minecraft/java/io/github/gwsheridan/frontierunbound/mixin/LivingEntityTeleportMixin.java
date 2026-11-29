package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityTeleportMixin {
    @Inject(method = "canRandomlyTeleportTo", at = @At("HEAD"), cancellable = true)
    private void frontierCheckRandomDestination(double x, double y, double z, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof ServerPlayer player && !player.isSpectator()
            && !FrontierServer.permitsDestination(player, player.level(), x, z)) {
            result.setReturnValue(false);
        }
    }
}
