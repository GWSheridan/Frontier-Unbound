package io.github.gwsheridan.frontierunbound.neoforge;

import io.github.gwsheridan.frontierunbound.FrontierCommands;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(FrontierServer.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint() {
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
}
