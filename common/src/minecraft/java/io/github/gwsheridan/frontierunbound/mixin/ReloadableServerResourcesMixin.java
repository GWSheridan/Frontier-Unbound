package io.github.gwsheridan.frontierunbound.mixin;

import io.github.gwsheridan.frontierunbound.CampaignDatapack;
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
abstract class ReloadableServerResourcesMixin implements CampaignDatapack.Access {
    @Unique private CampaignDatapack frontier$campaign = CampaignDatapack.EMPTY;

    @Inject(method = "loadResources", at = @At("RETURN"), cancellable = true)
    private static void frontierCaptureCampaign(ResourceManager manager, LayeredRegistryAccess<RegistryLayer> registries,
                                                List<Registry.PendingTags<?>> tags, FeatureFlagSet features,
                                                Commands.CommandSelection selection, PermissionSet permissions,
                                                Executor background, Executor apply,
                                                CallbackInfoReturnable<CompletableFuture<ReloadableServerResources>> result) {
        result.setReturnValue(result.getReturnValue().thenApply(resources -> {
            ((CampaignDatapack.Access) resources).frontier$setCampaign(CampaignDatapack.load(manager));
            return resources;
        }));
    }

    @Override
    public CampaignDatapack frontier$campaign() {
        return frontier$campaign;
    }

    @Override
    public void frontier$setCampaign(CampaignDatapack campaign) {
        frontier$campaign = campaign;
    }
}
