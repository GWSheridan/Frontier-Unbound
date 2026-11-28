package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BottleItem.class)
abstract class BottleItemMixin {
    @Inject(method = "turnBottleIntoItem", at = @At("RETURN"))
    private void frontierBottleBreath(ItemStack empty, Player player, ItemStack filled, CallbackInfoReturnable<ItemStack> result) {
        if (filled.is(Items.DRAGON_BREATH) && player instanceof ServerPlayer serverPlayer) {
            var frontier = FrontierServer.get(serverPlayer.level().getServer());
            if (frontier != null) {
                frontier.bottledBreath(serverPlayer);
            }
        }
    }
}
