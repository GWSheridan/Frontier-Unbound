package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.FrontierDatapackSettings;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ReloadableServerResources.class)
abstract class ReloadableServerResourcesMixin implements FrontierDatapackSettings.Access {
    @Unique private FrontierDatapackSettings frontier$settings = FrontierDatapackSettings.EMPTY;

    @Inject(method = "loadResources", at = @At("RETURN"), cancellable = true)
    private static void frontierCaptureSettings(ResourceManager manager, LayeredRegistryAccess<RegistryLayer> registries,
                                                List<Registry.PendingTags<?>> tags, FeatureFlagSet features,
                                                Commands.CommandSelection selection, PermissionSet permissions,
                                                Executor background, Executor apply,
                                                CallbackInfoReturnable<CompletableFuture<ReloadableServerResources>> result) {
        result.setReturnValue(result.getReturnValue().thenApply(resources -> {
            ((FrontierDatapackSettings.Access) resources).frontier$setSettings(FrontierDatapackSettings.load(manager));
            return resources;
        }));
    }

    @Override
    public FrontierDatapackSettings frontier$settings() {
        return frontier$settings;
    }

    @Override
    public void frontier$setSettings(FrontierDatapackSettings settings) {
        frontier$settings = settings;
    }
}
