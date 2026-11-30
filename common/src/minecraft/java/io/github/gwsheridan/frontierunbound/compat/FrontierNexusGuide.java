package io.github.gwsheridan.frontierunbound.compat;

import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import net.minecraft.network.chat.Component;

final class FrontierNexusGuide {
    private FrontierNexusGuide() {
    }

    static Component[] describe(NexusTier tier) {
        return new Component[] {
            Component.translatable("frontierunbound.nexus.guide.access",
                Component.translatable("frontierunbound.nexus.tier." + tier.id())),
            Component.translatable("frontierunbound.nexus.guide." + tier.id())
        };
    }
}
