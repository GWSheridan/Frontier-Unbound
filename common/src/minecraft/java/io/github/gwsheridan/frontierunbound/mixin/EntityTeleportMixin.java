package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityTeleportMixin {
    @Inject(method = "teleport", at = @At("HEAD"), cancellable = true)
    private void frontierCheckVehicleDestination(TeleportTransition transition, CallbackInfoReturnable<Entity> result) {
        var entity = (Entity) (Object) this;
        if (entity.isVehicle() && !FrontierServer.permitsTeleport(entity, transition) && entity.countPlayerPassengers() > 0) {
            result.setReturnValue(null);
        }
    }
}
