package io.github.gwsheridan.frontierunbound.mixin.client;

import io.github.gwsheridan.frontierunbound.client.NotificationOptionsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin {
    @ModifyArg(method = "init", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToContents(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"))
    private LayoutElement addFrontierSettings(LayoutElement contents) {
        if (contents instanceof GridLayout grid) {
            grid.addChild(Button.builder(Component.translatable("frontierunbound.notice.options.button"), button ->
                Minecraft.getInstance().gui.setScreen(new NotificationOptionsScreen((Screen) (Object) this)))
                .width(200).build(), 5, 0, 1, 2);
        }
        return contents;
    }
}
