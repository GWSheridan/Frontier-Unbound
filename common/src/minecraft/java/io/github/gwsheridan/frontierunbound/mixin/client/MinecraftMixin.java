package io.github.gwsheridan.frontierunbound.mixin.client;

import io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void frontierDashboardKey(CallbackInfo info) {
        FrontierDashboardClient.tick((Minecraft) (Object) this);
    }
}
