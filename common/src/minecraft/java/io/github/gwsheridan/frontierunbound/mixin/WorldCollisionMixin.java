package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierBorder;
import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import java.util.ArrayList;
import java.util.List;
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
        var chunks = FrontierBorder.chunks(level.getWorldBorder());
        if (chunks == null || chunks.territory().bootstrap() || source == null
            || !(source instanceof Player) && source.countPlayerPassengers() == 0) {
            return;
        }
        var sourceChunk = ChunkCell.at(source.getX(), source.getZ());
        var additional = chunks.collisions(sweptBox, sourceChunk.x(), sourceChunk.z());
        if (!additional.isEmpty()) {
            var colliders = new ArrayList<>(result.getReturnValue());
            colliders.addAll(additional);
            result.setReturnValue(colliders);
        }
    }
}
