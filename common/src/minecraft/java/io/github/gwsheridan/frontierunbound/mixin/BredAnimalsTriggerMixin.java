package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.advancements.triggers.BredAnimalsTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BredAnimalsTrigger.class)
abstract class BredAnimalsTriggerMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void frontierBred(ServerPlayer player, Animal first, Animal second, AgeableMob child, CallbackInfo callback) {
        var frontier = FrontierServer.get(player.level().getServer());
        if (frontier != null) {
            frontier.bred(player, first, second, child);
        }
    }
}
