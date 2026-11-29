package io.github.gwsheridan.frontierunbound.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerAnimalInteractionMixin {
    @WrapMethod(method = "interactOn")
    private InteractionResult frontierAnimalInteraction(Entity target, InteractionHand hand, Vec3 location,
        Operation<InteractionResult> original) {
        if (!((Object) this instanceof ServerPlayer player)) {
            return original.call(target, hand, location);
        }
        var level = player.level();
        var frontier = FrontierServer.get(level.getServer());
        if (frontier != null && frontier.restrictedReach() && level == level.getServer().overworld()
            && !FrontierServer.permitsInteraction(player, level, target.blockPosition())) {
            return InteractionResult.FAIL;
        }
        var sheep = target instanceof Sheep candidate && candidate.readyForShearing() ? candidate : null;
        var animal = target instanceof AgeableMob candidate && !candidate.isBaby()
            && (candidate.getType() == EntityTypes.COW || candidate.getType() == EntityTypes.GOAT) ? candidate : null;
        var young = target instanceof AgeableMob candidate && candidate.isBaby()
            && (candidate.getType() == EntityTypes.COW || candidate.getType() == EntityTypes.CHICKEN) ? candidate : null;
        int previousAge = young == null ? 0 : young.getAge();
        var held = player.getItemInHand(hand);
        int emptyBuckets = animal != null && held.is(Items.BUCKET) ? held.getCount() : 0;
        if (sheep == null && emptyBuckets == 0 && young == null) {
            return original.call(target, hand, location);
        }
        var result = original.call(target, hand, location);
        if (!result.consumesAction()) {
            return result;
        }
        if (frontier != null) {
            if (sheep != null && sheep.isSheared()) {
                frontier.sheared(player, sheep);
            } else if (emptyBuckets > 0) {
                var after = player.getItemInHand(hand);
                // With stacked buckets, Minecraft puts the filled bucket into the inventory or drops it.
                if (after.is(Items.MILK_BUCKET) || (after.is(Items.BUCKET) && after.getCount() < emptyBuckets)) {
                    frontier.milked(player, animal);
                }
            } else if (young != null && young.getAge() > previousAge) {
                frontier.fedYoungAnimal(player, young);
            }
        }
        return result;
    }
}
