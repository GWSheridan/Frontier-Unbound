package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.List;
import net.minecraft.advancements.triggers.RecipeCraftedTrigger;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeCraftedTrigger.class)
abstract class RecipeCraftedTriggerMixin {
    @Unique private static final Identifier FRONTIER_SHULKER_BOX = Identifier.withDefaultNamespace("shulker_box");

    @Inject(method = "trigger", at = @At("TAIL"))
    private void frontierCraftedEndCache(ServerPlayer player, ResourceKey<Recipe<?>> recipe, List<ItemStack> ingredients,
        CallbackInfo callback) {
        if (recipe.identifier().equals(FRONTIER_SHULKER_BOX)) {
            var frontier = FrontierServer.get(player.level().getServer());
            if (frontier != null) {
                frontier.craftedEndCache(player);
            }
        }
    }
}
