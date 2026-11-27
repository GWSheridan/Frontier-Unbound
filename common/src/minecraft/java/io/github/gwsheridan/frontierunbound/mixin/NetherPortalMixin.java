package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetherPortalBlock.class)
abstract class NetherPortalMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void frontierCheckEntry(ServerLevel current, Entity entity, BlockPos portal,
                                    CallbackInfoReturnable<TeleportTransition> result) {
        if (entity instanceof ServerPlayer player) {
            var target = current.getServer().getLevel(current.dimension() == Level.NETHER ? Level.OVERWORLD : Level.NETHER);
            if (!FrontierServer.checkPortalEntry(player, target)) {
                result.setReturnValue(null);
            }
        }
    }

    @Inject(method = "getPortalDestination", at = @At("RETURN"), cancellable = true)
    private void frontierSafeDestination(ServerLevel current, Entity entity, BlockPos portal,
                                         CallbackInfoReturnable<TeleportTransition> result) {
        if (entity instanceof ServerPlayer player) {
            var target = current.getServer().getLevel(current.dimension() == Level.NETHER ? Level.OVERWORLD : Level.NETHER);
            var original = result.getReturnValue();
            var checked = FrontierServer.validatePortal(player, target, original);
            if (checked != original) {
                result.setReturnValue(checked);
            }
        }
    }
}
