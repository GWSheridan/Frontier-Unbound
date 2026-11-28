package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ThrownEnderpearl.class)
abstract class ThrownEnderpearlMixin {
    @ModifyArg(method = "onHit", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;"))
    private TeleportTransition frontierTrackTraverse(TeleportTransition transition) {
        var pearl = (ThrownEnderpearl) (Object) this;
        if (!(pearl.getOwner() instanceof ServerPlayer player) || transition.newLevel() != player.level()) {
            return transition;
        }
        var frontier = FrontierServer.get(player.level().getServer());
        if (frontier == null) {
            return transition;
        }
        var start = player.position();
        return new TeleportTransition(transition.newLevel(), transition.position(), transition.deltaMovement(),
            transition.yRot(), transition.xRot(), transition.missingRespawnBlock(), transition.asPassenger(), transition.relatives(),
            transition.postTeleportTransition().then(entity -> {
                if (entity instanceof ServerPlayer arrived) {
                    frontier.pearlTraversed(arrived, start);
                }
            }));
    }
}
