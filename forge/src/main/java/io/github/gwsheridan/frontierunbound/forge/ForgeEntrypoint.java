package io.github.gwsheridan.frontierunbound.forge;

import io.github.gwsheridan.frontierunbound.FrontierCommands;
import io.github.gwsheridan.frontierunbound.FrontierDashboardNetwork;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient;
import io.github.gwsheridan.frontierunbound.client.FrontierGuardianRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.registries.RegisterEvent;

@Mod(FrontierServer.MOD_ID)
public final class ForgeEntrypoint {
    public ForgeEntrypoint(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> {
            event.register(Registries.ENTITY_TYPE, FrontierGuardian.ID, FrontierGuardian::createType);
            for (NexusTier tier : NexusTier.values()) {
                event.register(Registries.BLOCK, NexusBlock.id(tier), () -> new NexusBlock(tier));
                event.register(Registries.ITEM, NexusBlock.id(tier), () -> NexusBlock.createItem(tier));
            }
        });
        EntityAttributeCreationEvent.BUS.addListener(event -> event.put(FrontierGuardian.type(), FrontierGuardian.attributes().build()));
        BuildCreativeModeTabContentsEvent.BUS.addListener(event -> {
            if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
                for (NexusTier tier : NexusTier.values()) {
                    event.accept(NexusBlock.item(tier));
                }
            }
        });
        var channel = ChannelBuilder.named(FrontierDashboardPayload.TYPE.id()).networkProtocolVersion(1)
            .optional().simpleChannel();
        channel.messageBuilder(FrontierDashboardPayload.class, NetworkDirection.PLAY_TO_CLIENT)
            .codec(FrontierDashboardPayload.CODEC)
            .consumerMainThread((payload, packetContext) -> FrontierDashboardNetwork.receive(packetContext.getConnection(), payload))
            .add();
        channel.build();
        FrontierDashboardNetwork.registerSender((player, payload) -> {
            var connection = player.connection.getConnection();
            if (!channel.isRemotePresent(connection)) {
                return false;
            }
            channel.send(payload, connection);
            return true;
        });
        if (FMLEnvironment.dist.isClient()) {
            registerClient();
        }
        RegisterCommandsEvent.BUS.addListener(event -> FrontierCommands.register(event.getDispatcher()));
        ServerAboutToStartEvent.BUS.addListener(event -> FrontierServer.starting(event.getServer()));
        ServerStartedEvent.BUS.addListener(event -> FrontierServer.started(event.getServer()));
        ServerStoppingEvent.BUS.addListener(event -> FrontierServer.stopping(event.getServer()));
        ServerStoppedEvent.BUS.addListener(event -> FrontierServer.stopped(event.getServer()));
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> {
            var frontier = FrontierServer.get(event.server());
            if (frontier != null) frontier.tick();
        });
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                var frontier = FrontierServer.get(player.level().getServer());
                if (frontier != null) frontier.onJoin(player);
            }
        });
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                var frontier = FrontierServer.get(player.level().getServer());
                if (frontier != null) frontier.onLeave(player);
            }
        });
        LivingDeathEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (event.getEntity().level() instanceof ServerLevel level) {
                var frontier = FrontierServer.get(level.getServer());
                if (frontier != null) frontier.killed(event.getEntity(), event.getSource());
            }
        });
    }

    private static void registerClient() {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event ->
            event.registerEntityRenderer(FrontierGuardian.type(), FrontierGuardianRenderer::new));
        RegisterKeyMappingsEvent.BUS.addListener(event -> event.register(FrontierDashboardClient.OPEN));
    }
}
