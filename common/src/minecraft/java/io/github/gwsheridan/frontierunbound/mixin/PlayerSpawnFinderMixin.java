package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerSpawnFinder.class)
abstract class PlayerSpawnFinderMixin {
    @Inject(method = "findSpawn", at = @At("HEAD"), cancellable = true)
    private static void frontierSpawn(ServerLevel level, BlockPos suggestion,
                                      CallbackInfoReturnable<CompletableFuture<Vec3>> result) {
        FrontierServer frontier = FrontierServer.get(level.getServer());
        if (frontier != null) {
            BlockPos spawn = frontier.spawnOverride(level);
            if (spawn != null) {
                result.setReturnValue(CompletableFuture.completedFuture(Vec3.atBottomCenterOf(spawn)));
            }
        }
    }
}
