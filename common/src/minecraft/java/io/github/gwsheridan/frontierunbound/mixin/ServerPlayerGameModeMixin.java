package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.FrontierServer.BlockUseSnapshot;
import io.github.gwsheridan.frontierunbound.FrontierServer.MiningSnapshot;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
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
    @Unique private final Deque<MiningSnapshot> frontierBreaks = new ArrayDeque<>();
    @Unique private final Deque<BlockUseSnapshot> frontierUses = new ArrayDeque<>();

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void frontierCaptureBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (!FrontierServer.permitsInteraction(player.level(), pos)) {
            result.setReturnValue(false);
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        boolean correctTool = player.hasCorrectToolForDrops(state);
        boolean silkTouch = false;
        int fortune = 0;
        if (correctTool && state.is(BlockTags.ORES)) {
            for (var entry : player.getMainHandItem().getEnchantments().entrySet()) {
                var enchantment = entry.getKey();
                if (enchantment.is(Enchantments.SILK_TOUCH)) {
                    silkTouch = true;
                } else if (enchantment.is(Enchantments.FORTUNE)) {
                    fortune = entry.getIntValue();
                }
            }
        }
        frontierBreaks.push(new MiningSnapshot(state, correctTool, silkTouch, fortune));
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void frontierFinishBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        var snapshot = frontierBreaks.pop();
        if (result.getReturnValueZ() && player.level().getBlockState(pos).getBlock() != snapshot.state().getBlock()) {
            FrontierServer frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.mined(player, pos, snapshot);
            }
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void frontierCheckUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                  BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!FrontierServer.permitsInteraction(serverLevel, pos)) {
            result.setReturnValue(InteractionResult.FAIL);
            return;
        }
        frontierUses.push(new BlockUseSnapshot(serverLevel.getBlockState(pos), stack.getItem(), stack.is(ItemTags.HOES)));
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void frontierFinishUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                    BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        var snapshot = frontierUses.pop();
        BlockPos pos = hit.getBlockPos();
        if (result.getReturnValue().consumesAction()) {
            var after = serverLevel.getBlockState(pos);
            var frontier = FrontierServer.get(serverLevel.getServer());
            if (after != snapshot.state() && frontier != null && player.level() == serverLevel) {
                frontier.used(player, pos, snapshot, after);
            }
        }
    }
}
