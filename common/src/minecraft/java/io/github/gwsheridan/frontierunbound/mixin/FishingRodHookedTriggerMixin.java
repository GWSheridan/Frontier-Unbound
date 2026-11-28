package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.Collection;
import net.minecraft.advancements.triggers.FishingRodHookedTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FishingRodHookedTrigger.class)
abstract class FishingRodHookedTriggerMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void frontierFishingCatch(ServerPlayer player, ItemStack rod, FishingHook hook,
                                     Collection<ItemStack> loot, CallbackInfo callback) {
        if (!loot.isEmpty()) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.caughtFish(player, hook, loot);
            }
        }
    }
}
