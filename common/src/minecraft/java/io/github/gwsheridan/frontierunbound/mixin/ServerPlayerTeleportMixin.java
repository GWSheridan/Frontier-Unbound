package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerTeleportMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void frontierCheckDirectTeleport(double x, double y, double z, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        if (!player.isSpectator() && !FrontierServer.permitsDestination(player, player.level(), x, z)) {
            callback.cancel();
        }
    }

    @Inject(method = "teleportRelative(DDD)V", at = @At("HEAD"), cancellable = true)
    private void frontierCheckRelativeTeleport(double dx, double dy, double dz, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        if (!player.isSpectator()
            && !FrontierServer.permitsDestination(player, player.level(), player.getX() + dx, player.getZ() + dz)) {
            callback.cancel();
        }
    }

    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;",
        at = @At("HEAD"), cancellable = true)
    private void frontierCheckDestination(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> result) {
        var player = (ServerPlayer) (Object) this;
        if (!player.isSpectator() && !FrontierServer.permitsTeleport(player, transition)) {
            result.setReturnValue(null);
        }
    }

    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;",
        at = @At("RETURN"))
    private void frontierRecordArrival(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> result) {
        if (result.getReturnValue() != null) {
            FrontierServer.arrived(result.getReturnValue());
        }
    }
}
