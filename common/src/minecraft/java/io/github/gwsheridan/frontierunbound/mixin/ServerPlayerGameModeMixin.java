package io.github.gwsheridan.frontierunbound.mixin;

import com.mojang.datafixers.util.Pair;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;
    @Unique private final Deque<Pair<BlockState, Boolean>> frontierBreaks = new ArrayDeque<>();

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void frontierCaptureBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (!FrontierServer.permitsInteraction(player.level(), pos)) {
            result.setReturnValue(false);
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        frontierBreaks.push(Pair.of(state, player.hasCorrectToolForDrops(state)));
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void frontierFinishBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var snapshot = frontierBreaks.pop();
        if (result.getReturnValueZ() && player.level().getBlockState(pos).getBlock() != snapshot.getFirst().getBlock()) {
            FrontierServer frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.mined(player, pos, snapshot.getFirst(), snapshot.getSecond());
            }
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void frontierCheckUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                  BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        if (level instanceof ServerLevel serverLevel && !FrontierServer.permitsInteraction(serverLevel, hit.getBlockPos())) {
            result.setReturnValue(InteractionResult.FAIL);
        }
    }
}
