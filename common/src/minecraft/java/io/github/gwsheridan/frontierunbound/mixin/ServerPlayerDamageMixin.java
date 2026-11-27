package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerDamageMixin {
    @ModifyArgs(method = "hurtServer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private void frontierWard(Args args) {
        ServerLevel level = args.get(0);
        var frontier = FrontierServer.get(level.getServer());
        if (frontier != null) {
            DamageSource source = args.get(1);
            float damage = args.get(2);
            args.set(2, frontier.protectedDamage((ServerPlayer) (Object) this, level, source, damage));
        }
    }
}
