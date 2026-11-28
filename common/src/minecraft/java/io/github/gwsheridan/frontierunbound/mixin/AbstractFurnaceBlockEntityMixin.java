package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "setRecipeUsed", at = @At("TAIL"))
    private void frontierCompletedSmelt(RecipeHolder<?> recipe, CallbackInfo callback) {
        var furnace = (AbstractFurnaceBlockEntity) (Object) this;
        if (recipe != null && furnace.getBlockState().is(Blocks.FURNACE)
            && furnace.getLevel() instanceof ServerLevel level) {
            var frontier = FrontierServer.get(level.getServer());
            if (frontier != null) {
                frontier.furnaceCompleted(level, furnace.getBlockPos(), recipe.id().identifier().toString());
            }
        }
    }
}
