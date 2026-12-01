package io.github.gwsheridan.frontierunbound.mixin.client;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.server.ReloadableServerResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ReloadableServerResources.class)
public interface ReloadableServerResourcesAccessor {
    @Accessor("postponedTags")
    List<Registry.PendingTags<?>> frontier$pendingTags();
}
