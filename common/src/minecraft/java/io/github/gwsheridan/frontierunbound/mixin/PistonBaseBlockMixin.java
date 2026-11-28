package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    @Redirect(method = "moveBlocks", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;setBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void frontierMovePlacement(Level level, BlockEntity entity) {
        level.setBlockEntity(entity);
        if (level instanceof ServerLevel serverLevel && entity instanceof PistonMovingBlockEntity moving
            && !moving.isSourcePiston()) {
            var frontier = FrontierServer.get(serverLevel.getServer());
            if (frontier != null) {
                var destination = moving.getBlockPos();
                frontier.movePlacement(serverLevel, destination.relative(moving.getMovementDirection().getOpposite()), destination);
            }
        }
    }
}
