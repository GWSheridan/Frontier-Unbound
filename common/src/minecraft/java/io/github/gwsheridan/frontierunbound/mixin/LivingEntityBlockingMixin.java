package io.github.gwsheridan.frontierunbound.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
abstract class LivingEntityBlockingMixin {
    @WrapMethod(method = "applyItemBlocking")
    private float frontierShieldBlock(ServerLevel level, DamageSource source, float damage, Operation<Float> original) {
        if (!((Object) this instanceof ServerPlayer player)) {
            return original.call(level, source, damage);
        }
        // The shield can break while blocking this hit.
        var blockingItem = player.getItemBlockingWith();
        boolean shield = blockingItem != null && blockingItem.is(Items.SHIELD);
        float blockedDamage = original.call(level, source, damage);
        if (shield && blockedDamage > 0) {
            var frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.blockedProjectile(player, source);
                if (blockingItem.isEmpty()) {
                    frontier.brokeShield(player, source);
                }
            }
        }
        return blockedDamage;
    }
}
