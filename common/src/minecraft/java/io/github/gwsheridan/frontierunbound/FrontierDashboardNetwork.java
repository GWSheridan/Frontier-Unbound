package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;

public final class FrontierDashboardNetwork {
    private static final Map<Connection, FrontierDashboardPayload> RECEIVED =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Connection, NexusTier> NEXUS_REQUESTS =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static BiPredicate<ServerPlayer, FrontierDashboardPayload> sender;

    private FrontierDashboardNetwork() {
    }

    public static void registerSender(BiPredicate<ServerPlayer, FrontierDashboardPayload> transport) {
        sender = transport;
    }

    public static boolean send(ServerPlayer player, FrontierDashboardPayload payload) {
        return sender != null && sender.test(player, payload);
    }

    public static void receive(Connection connection, FrontierDashboardPayload payload) {
        RECEIVED.put(connection, payload);
        if (payload.openNexus() != null) {
            NEXUS_REQUESTS.put(connection, payload.openNexus());
        }
    }

    public static FrontierDashboardPayload latest(Connection connection) {
        return RECEIVED.get(connection);
    }

    public static NexusTier consumeNexusRequest(Connection connection) {
        return NEXUS_REQUESTS.remove(connection);
    }
}
