package io.github.gwsheridan.frontierunbound.fabric;

import io.github.gwsheridan.frontierunbound.FrontierCommands;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;

public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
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
