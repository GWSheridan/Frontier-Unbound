package io.github.gwsheridan.frontierunbound.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerShearingMixin {
    @WrapMethod(method = "interactOn")
    private InteractionResult frontierSheared(Entity target, InteractionHand hand, Vec3 location,
        Operation<InteractionResult> original) {
        if (!((Object) this instanceof ServerPlayer player) || !(target instanceof Sheep sheep) || !sheep.readyForShearing()) {
            return original.call(target, hand, location);
        }
        // Shearing can be handled by the sheep or by the held item.
        var result = original.call(target, hand, location);
        if (result.consumesAction() && sheep.isSheared()) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.sheared(player, sheep);
            }
        }
        return result;
    }
}
