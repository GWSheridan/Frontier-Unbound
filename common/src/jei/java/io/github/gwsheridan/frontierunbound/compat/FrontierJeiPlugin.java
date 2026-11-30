package io.github.gwsheridan.frontierunbound.compat;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class FrontierJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "nexus_info");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (NexusTier tier : NexusTier.values()) {
            registration.addIngredientInfo(NexusBlock.item(tier),
                Component.translatable("frontierunbound.jei.nexus.access",
                    Component.translatable("frontierunbound.nexus.tier." + tier.id())),
                Component.translatable("frontierunbound.jei.nexus." + tier.id()));
        }
    }
}
