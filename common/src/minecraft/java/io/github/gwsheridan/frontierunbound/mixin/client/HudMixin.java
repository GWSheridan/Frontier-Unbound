package io.github.gwsheridan.frontierunbound.mixin.client;

import io.github.gwsheridan.frontierunbound.client.FrontierNotifications;
import io.github.gwsheridan.frontierunbound.client.FrontierProgressHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
    @Shadow public abstract boolean isHidden();

    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void frontierNotification(Component message, boolean animate, CallbackInfo callback) {
        if (FrontierNotifications.accept(message)) {
            callback.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void extractFrontierNotification(GuiGraphicsExtractor graphics, DeltaTracker tracker, CallbackInfo callback) {
        if (!isHidden()) {
            FrontierProgressHud.render(graphics);
            FrontierNotifications.render(graphics);
        }
    }
}
