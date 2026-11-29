package io.github.gwsheridan.frontierunbound.neoforge;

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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(FrontierServer.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> {
            event.register(Registries.ENTITY_TYPE, FrontierGuardian.ID, FrontierGuardian::createType);
            for (NexusTier tier : NexusTier.values()) {
                event.register(Registries.BLOCK, NexusBlock.id(tier), () -> new NexusBlock(tier));
                event.register(Registries.ITEM, NexusBlock.id(tier), () -> NexusBlock.createItem(tier));
            }
        });
        modBus.addListener((EntityAttributeCreationEvent event) ->
            event.put(FrontierGuardian.type(), FrontierGuardian.attributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
                for (NexusTier tier : NexusTier.values()) {
                    event.accept(NexusBlock.item(tier));
                }
            }
        });
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional()
            .playToClient(FrontierDashboardPayload.TYPE, FrontierDashboardPayload.CODEC));
        FrontierDashboardNetwork.registerSender((player, payload) -> {
            if (!NetworkRegistry.hasChannel(player.connection, FrontierDashboardPayload.TYPE.id())) {
                return false;
            }
            PacketDistributor.sendToPlayer(player, payload);
            return true;
        });
        if (FMLEnvironment.getDist().isClient()) {
            registerClient(modBus);
        }
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent event) -> FrontierCommands.register(event.getDispatcher()));
        bus.addListener((ServerAboutToStartEvent event) -> FrontierServer.starting(event.getServer()));
        bus.addListener((ServerStartedEvent event) -> FrontierServer.started(event.getServer()));
        bus.addListener((ServerStoppingEvent event) -> FrontierServer.stopping(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> FrontierServer.stopped(event.getServer()));
        bus.addListener((ServerTickEvent.Post event) -> {
            var frontier = FrontierServer.get(event.getServer());
            if (frontier != null) frontier.tick();
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                var frontier = FrontierServer.get(player.level().getServer());
                if (frontier != null) frontier.onJoin(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                var frontier = FrontierServer.get(player.level().getServer());
                if (frontier != null) frontier.onLeave(player);
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (event.getEntity().level() instanceof ServerLevel level) {
                var frontier = FrontierServer.get(level.getServer());
                if (frontier != null) frontier.killed(event.getEntity(), event.getSource());
            }
        });
    }

    private static void registerClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
            event.registerEntityRenderer(FrontierGuardian.type(), FrontierGuardianRenderer::new));
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(FrontierDashboardClient.OPEN));
        modBus.addListener((RegisterClientPayloadHandlersEvent event) -> event.register(FrontierDashboardPayload.TYPE,
            (payload, context) -> FrontierDashboardNetwork.receive(context.connection(), payload)));
    }
}
