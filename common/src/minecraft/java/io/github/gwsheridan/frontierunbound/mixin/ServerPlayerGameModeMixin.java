package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.FrontierServer.BlockUseSnapshot;
import io.github.gwsheridan.frontierunbound.FrontierServer.MiningSnapshot;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
        if (!FrontierServer.permitsInteraction(player, player.level(), pos)) {
            result.setReturnValue(false);
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        boolean correctTool = player.hasCorrectToolForDrops(state);
        var tool = player.getMainHandItem();
        boolean silkTouch = false;
        int fortune = 0;
        boolean hive = state.is(Blocks.BEE_NEST) || state.is(Blocks.BEEHIVE);
        if (correctTool && (state.is(BlockTags.ORES) || hive || state.is(Blocks.SCULK_SHRIEKER) || state.is(Blocks.GLOWSTONE)
            || state.is(Blocks.CLAY) || state.is(Blocks.GRAVEL) || state.is(Blocks.SEA_LANTERN)
            || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE))) {
            for (var entry : tool.getEnchantments().entrySet()) {
                var enchantment = entry.getKey();
                if (enchantment.is(Enchantments.SILK_TOUCH)) {
                    silkTouch = true;
                } else if (enchantment.is(Enchantments.FORTUNE)) {
                    fortune = entry.getIntValue();
                }
            }
        }
        boolean occupiedHive = hive && player.level().getBlockEntity(pos) instanceof BeehiveBlockEntity nest && nest.getOccupantCount() > 0;
        boolean lastDurability = tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() == 1;
        frontierBreaks.push(new MiningSnapshot(state, correctTool, silkTouch, fortune, frontierHasAttachedStem(pos, state),
            tool.is(ItemTags.PICKAXES), tool.is(ItemTags.SHOVELS), occupiedHive, lastDurability));
    }

    @Unique
    private boolean frontierHasAttachedStem(BlockPos fruit, BlockState state) {
        var stem = state.is(Blocks.MELON) ? Blocks.ATTACHED_MELON_STEM
            : state.is(Blocks.PUMPKIN) ? Blocks.ATTACHED_PUMPKIN_STEM : null;
        if (stem == null) {
            return false;
        }
        // The stem detaches when the fruit breaks, so check its connection before the break.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var neighbor = player.level().getBlockState(fruit.relative(side));
            if (neighbor.is(stem) && neighbor.getValue(AttachedStemBlock.FACING) == side.getOpposite()) {
                return true;
            }
        }
        return false;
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
        if (!FrontierServer.permitsInteraction(player, serverLevel, pos)) {
            result.setReturnValue(InteractionResult.FAIL);
            return;
        }
        var state = serverLevel.getBlockState(pos);
        frontierUses.push(new BlockUseSnapshot(state, stack.getItem(), stack.is(ItemTags.HOES),
            frontierUnlitLamp(serverLevel, pos, state)));
    }

    @Unique
    private static BlockPos frontierUnlitLamp(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(Blocks.LEVER) || state.getValue(BlockStateProperties.POWERED)) {
            return null;
        }
        var support = switch (state.getValue(BlockStateProperties.ATTACH_FACE)) {
            case FLOOR -> pos.below();
            case CEILING -> pos.above();
            case WALL -> pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        };
        var lamp = level.getBlockState(support);
        return lamp.is(Blocks.REDSTONE_LAMP) && !lamp.getValue(BlockStateProperties.LIT) ? support : null;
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
