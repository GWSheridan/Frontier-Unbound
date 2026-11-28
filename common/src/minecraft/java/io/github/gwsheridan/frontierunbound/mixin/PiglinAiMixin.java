package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PiglinAi.class)
abstract class PiglinAiMixin {
    @Inject(method = "mobInteract", at = @At("RETURN"))
    private static void frontierAcceptedGold(ServerLevel level, Piglin piglin, Player player, InteractionHand hand,
                                             CallbackInfoReturnable<InteractionResult> result) {
        if (result.getReturnValue().consumesAction() && player instanceof ServerPlayer serverPlayer
            && serverPlayer.level() == level && piglin.isAdult() && piglin.getOffhandItem().is(Items.GOLD_INGOT)) {
            var frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.offeredGold(serverPlayer, piglin.blockPosition());
            }
        }
    }
}
