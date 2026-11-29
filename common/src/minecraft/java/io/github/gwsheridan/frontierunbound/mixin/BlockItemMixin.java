package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "placeBlock", at = @At("HEAD"), cancellable = true)
    private void frontierCheckPlacement(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> result) {
        if (context.getLevel() instanceof ServerLevel level) {
            boolean permitted = context.getPlayer() instanceof ServerPlayer player
                ? FrontierServer.permitsInteraction(player, level, context.getClickedPos())
                : FrontierServer.permitsInteraction(level, context.getClickedPos());
            if (!permitted) {
                result.setReturnValue(false);
            }
        }
    }

    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void frontierPlaced(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && context.getLevel() instanceof ServerLevel level) {
            FrontierServer frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.placed(level, context.getClickedPos(), state);
                if (context.getPlayer() instanceof ServerPlayer player) {
                    frontier.built(player, context.getClickedPos(), state, context.getItemInHand().getItem());
                }
            }
        }
    }
}
