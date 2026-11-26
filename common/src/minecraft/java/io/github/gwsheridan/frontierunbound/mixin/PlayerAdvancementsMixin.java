package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
abstract class PlayerAdvancementsMixin {
    @Shadow private ServerPlayer player;

    @Inject(method = "award", at = @At("RETURN"))
    private void frontierAward(AdvancementHolder advancement, String criterion, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
            FrontierServer frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.advancement(player, advancement);
            }
        }
    }
}
