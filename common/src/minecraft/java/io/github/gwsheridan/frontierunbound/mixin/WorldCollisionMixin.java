package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierBorder;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class WorldCollisionMixin {
    @Inject(method = "collectCollidersIgnoringWorldBorder(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;",
        at = @At("RETURN"), cancellable = true)
    private static void frontierChunkCollisions(Entity source, Level level, List<VoxelShape> entityColliders, AABB sweptBox,
                                                CallbackInfoReturnable<List<VoxelShape>> result) {
        if (source == null || !(source instanceof Player) && source.countPlayerPassengers() == 0) {
            return;
        }
        var chunks = FrontierBorder.chunks(level.getWorldBorder());
        var additional = new ArrayList<VoxelShape>();
        if (chunks != null && !chunks.territory().bootstrap()) {
            var sourceChunk = ChunkCell.at(source.getX(), source.getZ());
            additional.addAll(chunks.collisions(sweptBox, sourceChunk.x(), sourceChunk.z()));
        }
        if (level instanceof ServerLevel serverLevel) {
            var frontier = FrontierServer.get(serverLevel.getServer());
            if (frontier != null && frontier.restrictedReach() && level.dimension() == Level.OVERWORLD) {
                var narrowest = source.getSelfAndPassengers().filter(ServerPlayer.class::isInstance)
                    .map(ServerPlayer.class::cast).map(frontier::reachBoundary).filter(java.util.Objects::nonNull)
                    .min(java.util.Comparator.comparingInt(boundary -> boundary.bounds().width())).orElse(null);
                if (narrowest != null) {
                    additional.add(narrowest.collision());
                }
            }
        } else if (level.dimension() == Level.OVERWORLD
            && source.getSelfAndPassengers().anyMatch(rider -> rider instanceof Player player
                && player.isLocalPlayer() && !player.isCreative() && !player.isSpectator())) {
            var own = FrontierBorder.clientReach(level.getWorldBorder());
            if (own != null) {
                additional.add(own.collision());
            }
        }
        if (!additional.isEmpty()) {
            var colliders = new ArrayList<>(result.getReturnValue());
            colliders.addAll(additional);
            result.setReturnValue(colliders);
        }
    }
}
