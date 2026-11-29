package io.github.gwsheridan.frontierunbound.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TeleportRandomlyConsumeEffect.class)
abstract class TeleportRandomlyConsumeEffectMixin {
    @WrapMethod(method = "apply")
    private boolean frontierChorusCrossing(Level level, ItemStack stack, LivingEntity user, Operation<Boolean> original) {
        if (!(user instanceof ServerPlayer player) || !stack.is(Items.CHORUS_FRUIT)) {
            return original.call(level, stack, user);
        }
        var start = player.position();
        boolean teleported = original.call(level, stack, user);
        if (teleported && player.level() == level) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.chorusTeleported(player, start);
            }
        }
        return teleported;
    }
}
