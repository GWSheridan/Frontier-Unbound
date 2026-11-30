package io.github.gwsheridan.frontierunbound.compat;

import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;

public class FrontierReiPlugin implements REIClientPlugin {
    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (NexusTier tier : NexusTier.values()) {
            var stack = NexusBlock.item(tier).getDefaultInstance();
            registry.add(DefaultInformationDisplay.createFromEntry(EntryStack.of(VanillaEntryTypes.ITEM, stack), stack.getHoverName())
                .lines(FrontierNexusGuide.describe(tier)));
        }
    }
}
