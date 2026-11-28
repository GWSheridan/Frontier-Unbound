package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CompassItem.class)
abstract class CompassItemMixin {
    @Inject(method = "useOn", at = @At("RETURN"))
    private void frontierBoundCompass(UseOnContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (result.getReturnValue().consumesAction() && context.getLevel() instanceof ServerLevel level
            && context.getPlayer() instanceof ServerPlayer player && level.getBlockState(context.getClickedPos()).is(Blocks.LODESTONE)) {
            var frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.lodestoneBound(player, context.getClickedPos());
            }
        }
    }
}
