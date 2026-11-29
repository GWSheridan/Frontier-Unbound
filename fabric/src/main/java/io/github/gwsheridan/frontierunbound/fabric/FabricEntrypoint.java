package io.github.gwsheridan.frontierunbound.fabric;

import io.github.gwsheridan.frontierunbound.FrontierCommands;
import io.github.gwsheridan.frontierunbound.FrontierDashboardNetwork;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;

public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        var guardian = Registry.register(BuiltInRegistries.ENTITY_TYPE, FrontierGuardian.ID, FrontierGuardian.createType());
        FabricDefaultAttributeRegistry.register(guardian, FrontierGuardian.attributes());
        for (NexusTier tier : NexusTier.values()) {
            Registry.register(BuiltInRegistries.BLOCK, NexusBlock.id(tier), new NexusBlock(tier));
            Registry.register(BuiltInRegistries.ITEM, NexusBlock.id(tier), NexusBlock.createItem(tier));
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            for (NexusTier tier : NexusTier.values()) {
                entries.accept(NexusBlock.item(tier));
            }
        });
        PayloadTypeRegistry.clientboundPlay().register(FrontierDashboardPayload.TYPE, FrontierDashboardPayload.CODEC);
        FrontierDashboardNetwork.registerSender((player, payload) -> {
            if (!ServerPlayNetworking.canSend(player, FrontierDashboardPayload.TYPE)) {
                return false;
            }
            ServerPlayNetworking.send(player, payload);
            return true;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> FrontierCommands.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(FrontierServer::starting);
        ServerLifecycleEvents.SERVER_STARTED.register(FrontierServer::started);
        ServerLifecycleEvents.SERVER_STOPPING.register(FrontierServer::stopping);
        ServerLifecycleEvents.SERVER_STOPPED.register(FrontierServer::stopped);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var frontier = FrontierServer.get(server);
            if (frontier != null) frontier.tick();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, packetSender, server) -> {
            var frontier = FrontierServer.get(server);
            if (frontier != null) frontier.onJoin(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var frontier = FrontierServer.get(server);
            if (frontier != null) frontier.onLeave(handler.getPlayer());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity.level() instanceof ServerLevel level) {
                var frontier = FrontierServer.get(level.getServer());
                if (frontier != null) frontier.killed(entity, source);
            }
        });
    }
}
