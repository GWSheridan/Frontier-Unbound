package io.github.gwsheridan.frontierunbound.fabric;

import io.github.gwsheridan.frontierunbound.FrontierDashboardNetwork;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient;
import io.github.gwsheridan.frontierunbound.client.FrontierGuardianRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(FrontierGuardian.type(), FrontierGuardianRenderer::new);
        KeyMappingHelper.registerKeyMapping(FrontierDashboardClient.OPEN);
        ClientPlayNetworking.registerGlobalReceiver(FrontierDashboardPayload.TYPE, (payload, context) ->
            FrontierDashboardNetwork.receive(context.player().connection.getConnection(), payload));
    }
}
