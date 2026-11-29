package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
abstract class BucketItemMixin extends Item {
    protected BucketItemMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void frontierCheckBucketUse(Level level, Player user, InteractionHand hand,
                                        CallbackInfoReturnable<InteractionResult> result) {
        if (level instanceof ServerLevel serverLevel && user instanceof ServerPlayer player
            && frontierReachApplies(serverLevel)) {
            var hit = getPlayerPOVHitResult(level, user, ((BucketItem) (Object) this).getFluidContext());
            if (hit.getType() == HitResult.Type.BLOCK && !FrontierServer.permitsInteraction(player, serverLevel, hit.getBlockPos())) {
                result.setReturnValue(InteractionResult.FAIL);
            }
        }
    }

    @Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
    private void frontierCheckBucketPlacement(LivingEntity user, Level level, BlockPos pos, BlockHitResult hit,
                                               CallbackInfoReturnable<Boolean> result) {
        if (level instanceof ServerLevel serverLevel && user instanceof ServerPlayer player
            && frontierReachApplies(serverLevel) && !FrontierServer.permitsInteraction(player, serverLevel, pos)) {
            result.setReturnValue(false);
        }
    }

    @Unique
    private static boolean frontierReachApplies(ServerLevel level) {
        var server = level.getServer();
        var frontier = FrontierServer.get(server);
        return level == server.overworld() && frontier != null && frontier.restrictedReach();
    }
}
