package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class PlayerExhaustionMixin {
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float frontierHybridExhaustion(float amount) {
        if ((Object) this instanceof ServerPlayer player) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                return frontier.hybridExhaustion(player, amount);
            }
        }
        return amount;
    }
}
