package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierSiege;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class SiegeEntityMixin {
    @Inject(method = {"isIgnoringBlockTriggers", "dampensVibrations"}, at = @At("HEAD"), cancellable = true)
    private void frontierIgnoreSiegeBlockTriggers(CallbackInfoReturnable<Boolean> result) {
        var entity = (Entity) (Object) this;
        if (entity.level() instanceof ServerLevel level && FrontierSiege.protectsBlocks(entity, level, entity.blockPosition())) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
    private void frontierSkipSiegeSave(CallbackInfoReturnable<Boolean> result) {
        if (FrontierSiege.isMob((Entity) (Object) this)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "saveAsPassenger", at = @At("HEAD"), cancellable = true)
    private void frontierSkipSiegePassengerSave(ValueOutput output, CallbackInfoReturnable<Boolean> result) {
        if (FrontierSiege.isMob((Entity) (Object) this)) {
            result.setReturnValue(false);
        }
    }
}
