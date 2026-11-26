package io.github.gwsheridan.frontierunbound.mixin.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AdvancementTab.class)
abstract class AdvancementTabMixin {
    @Unique private static final Identifier FRONTIER_MAP =
        Identifier.fromNamespaceAndPath("frontierunbound", "textures/gui/frontier_map.png");
    @Unique private static final int MAP_PIXELS = 512;
    @Unique private static final int TEXTURE_SCALE = 2;
    @Shadow @Final private Identifier background;
    @Shadow private double scrollX;
    @Shadow private double scrollY;

    @Redirect(method = "extractContents", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void frontierMapTile(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier texture,
                                 int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        if (!FRONTIER_MAP.equals(texture)) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }
        int tileSize = MAP_PIXELS / TEXTURE_SCALE;
        int sourceX = Math.floorMod(x - Mth.floor(scrollX), tileSize) * TEXTURE_SCALE;
        int sourceY = Math.floorMod(y - Mth.floor(scrollY), tileSize) * TEXTURE_SCALE;
        graphics.blit(pipeline, texture, x, y, sourceX, sourceY, width, height,
            width * TEXTURE_SCALE, height * TEXTURE_SCALE, MAP_PIXELS, MAP_PIXELS);
    }

    @Inject(method = "getTitle", at = @At("HEAD"), cancellable = true)
    private void frontierTabTitle(CallbackInfoReturnable<Component> result) {
        if (FRONTIER_MAP.equals(background)) {
            result.setReturnValue(Component.translatable("frontierunbound.advancements.tab"));
        }
    }
}
