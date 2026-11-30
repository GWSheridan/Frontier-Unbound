package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerDamageMixin {
    @Unique private final Deque<Float> frontierHealthBeforeHit = new ArrayDeque<>();

    @Inject(method = "crit", at = @At("TAIL"))
    private void frontierCriticalDefeat(Entity target, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        var frontier = FrontierServer.get(player.level().getServer());
        if (frontier != null) {
            frontier.finishedCritical(player, target);
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void frontierCaptureHealth(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> result) {
        var player = (ServerPlayer) (Object) this;
        frontierHealthBeforeHit.push(player.getHealth() + player.getAbsorptionAmount());
    }

    @ModifyArgs(method = "hurtServer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private void frontierWard(Args args) {
        ServerLevel level = args.get(0);
        var frontier = FrontierServer.get(level.getServer());
        if (frontier != null) {
            DamageSource source = args.get(1);
            float damage = args.get(2);
            var player = (ServerPlayer) (Object) this;
            float wardDamage = frontier.protectedDamage(player, level, source, damage);
            args.set(2, frontier.hybridDamage(player, level, source, wardDamage));
        }
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void frontierTrackSurvivedHit(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> result) {
        float before = frontierHealthBeforeHit.pop();
        var player = (ServerPlayer) (Object) this;
        if (result.getReturnValueZ() && player.isAlive() && player.getHealth() + player.getAbsorptionAmount() < before) {
            var frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.survivedHit(player, level, source, damage);
            }
        }
    }
}
