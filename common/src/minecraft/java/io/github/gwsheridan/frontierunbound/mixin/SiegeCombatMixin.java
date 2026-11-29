package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierSiege;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class SiegeCombatMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void frontierCheckSiegeDamage(ServerLevel level, DamageSource source, float damage,
                                          CallbackInfoReturnable<Boolean> result) {
        var target = (LivingEntity) (Object) this;
        var frontier = FrontierServer.get(level.getServer());
        boolean outsideReach = frontier != null && frontier.restrictedReach() && level == level.getServer().overworld()
            && source.getEntity() instanceof ServerPlayer player && player.level() == level
            && !FrontierServer.permitsInteraction(player, level, target.blockPosition());
        if (outsideReach || !FrontierSiege.allowsDamage(level, target, source)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void frontierSkipSiegeLoot(ServerLevel level, DamageSource source, CallbackInfo callback) {
        if (FrontierSiege.isMob((LivingEntity) (Object) this)) {
            callback.cancel();
        }
    }
}
