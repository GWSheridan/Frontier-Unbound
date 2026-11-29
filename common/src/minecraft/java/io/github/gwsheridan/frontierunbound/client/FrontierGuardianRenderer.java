package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class FrontierGuardianRenderer
    extends MobRenderer<FrontierGuardian, FrontierGuardianRenderer.State, FrontierGuardianModel> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "textures/entity/frontier_guardian.png");

    public FrontierGuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new FrontierGuardianModel(), 1.05f);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FrontierGuardian guardian, State state, float partialTick) {
        super.extractRenderState(guardian, state, partialTick);
        state.charging = guardian.charging();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    public static final class State extends LivingEntityRenderState {
        boolean charging;
    }
}
