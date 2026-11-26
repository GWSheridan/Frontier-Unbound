package io.github.gwsheridan.frontierunbound.forge;

import io.github.gwsheridan.frontierunbound.FrontierCommands;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;

@Mod(FrontierServer.MOD_ID)
public final class ForgeEntrypoint {
    public ForgeEntrypoint() {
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
}
