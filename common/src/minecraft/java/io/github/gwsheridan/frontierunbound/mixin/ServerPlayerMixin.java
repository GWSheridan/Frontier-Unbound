package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "adjustSpawnLocation", at = @At("HEAD"), cancellable = true)
    private void frontierSpawn(ServerLevel level, BlockPos suggestion, CallbackInfoReturnable<BlockPos> result) {
        FrontierServer frontier = FrontierServer.get(level.getServer());
        if (frontier != null) {
            BlockPos spawn = frontier.spawnOverride(level);
            if (spawn != null) {
                result.setReturnValue(spawn);
            }
        }
    }
}
