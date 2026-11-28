package io.github.gwsheridan.frontierunbound.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ClearAllStatusEffectsConsumeEffect.class)
abstract class ClearStatusEffectsMixin {
    @WrapMethod(method = "apply")
    private boolean frontierCurePoison(Level level, ItemStack stack, LivingEntity entity, Operation<Boolean> original) {
        boolean poisonedBeforeMilk = stack.is(Items.MILK_BUCKET) && entity instanceof ServerPlayer && entity.hasEffect(MobEffects.POISON);
        boolean cleared = original.call(level, stack, entity);
        if (cleared && poisonedBeforeMilk && entity instanceof ServerPlayer player && !player.hasEffect(MobEffects.POISON)) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.clearedPoisonWithMilk(player);
            }
        }
        return cleared;
    }
}
