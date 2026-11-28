package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.advancements.triggers.UsedTotemTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(UsedTotemTrigger.class)
abstract class UsedTotemTriggerMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void frontierUsedTotem(ServerPlayer player, ItemStack stack, CallbackInfo callback) {
        if (stack.is(Items.TOTEM_OF_UNDYING)) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.usedTotem(player);
            }
        }
    }
}
