package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.NexusBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class FrontierJadePlugin implements IWailaPlugin, IBlockComponentProvider {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "nexus_progress");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(this, NexusBlock.class);
        registration.markAsClientFeature(ID);
    }

    @Override
    public Identifier getUid() {
        return ID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockState().getBlock() instanceof NexusBlock nexus)) {
            return;
        }
        tooltip.add(Component.translatable("frontierunbound.jade.nexus.tier",
            Component.translatable("frontierunbound.nexus.tier." + nexus.tier().id())));
        var payload = FrontierDashboardClient.latest();
        if (payload == null) {
            return;
        }
        var overview = payload.overview();
        if (overview == null) {
            tooltip.add(Component.translatable("frontierunbound.nexus.inactive"));
            return;
        }
        tooltip.add(Component.translatable("frontierunbound.nexus.stage", overview.stage()));
        tooltip.add(Component.translatable("frontierunbound.nexus.balance", FrontierDashboardClient.format(overview.spendable())));
    }
}
