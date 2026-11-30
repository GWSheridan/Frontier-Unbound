package io.github.gwsheridan.frontierunbound.compat;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiStack;
import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import java.util.List;
import net.minecraft.resources.Identifier;

@EmiEntrypoint
public final class FrontierEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        for (NexusTier tier : NexusTier.values()) {
            Identifier itemId = NexusBlock.id(tier);
            Identifier guideId = itemId.withPath("/nexus_info/" + tier.id());
            registry.addRecipe(new EmiInfoRecipe(
                List.of(EmiStack.of(NexusBlock.item(tier))),
                List.of(FrontierNexusGuide.describe(tier)),
                guideId));
        }
    }
}
