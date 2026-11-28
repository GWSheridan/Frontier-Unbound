package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrushableBlockEntity.class)
abstract class BrushableBlockEntityMixin {
    @Inject(method = "brushingCompleted", at = @At("TAIL"))
    private void frontierExcavated(ServerLevel level, LivingEntity brusher, ItemStack brush, CallbackInfo callback) {
        if (brusher instanceof ServerPlayer player && player.level() == level) {
            var blockEntity = (BrushableBlockEntity) (Object) this;
            var pos = blockEntity.getBlockPos();
            var state = blockEntity.getBlockState();
            if (state.getBlock() instanceof BrushableBlock block && level.getBlockState(pos).is(block.getTurnsInto())) {
                var frontier = FrontierServer.get(level.getServer());
                if (frontier != null) {
                    frontier.brushed(player, pos, state);
                }
            }
        }
    }
}
