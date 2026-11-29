package io.github.gwsheridan.frontierunbound.api;

import io.github.gwsheridan.frontierunbound.FrontierExtensions;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;

/** Loader-neutral hooks for companion mods on Minecraft 26.3. */
public final class FrontierApi {
    public static final int API_VERSION = 1;

    private FrontierApi() {
    }

    /** Registers a server-side callback. Register every hook before the first world starts. */
    public static void registerAbility(Identifier id, Trigger trigger, Ability callback) {
        FrontierExtensions.registerAbility(id, trigger, callback);
    }

    /** Attaches an ability to an item registered by another mod or by Minecraft. */
    public static void registerEquipment(Identifier id, Identifier item, EquipmentSlot slot, Identifier ability) {
        FrontierExtensions.registerEquipment(id, item, slot, ability);
    }

    /** Adds a world upgrade to the Nexus tree. Prerequisites use existing Frontier IDs or namespaced add-on IDs. */
    public static void registerUpgrade(Identifier id, String name, Branch branch, Tier tier, long price,
                                       List<String> prerequisites, Identifier ability) {
        FrontierExtensions.registerUpgrade(id, name, branch, tier, price, prerequisites, ability);
    }

    /** Registers a callback for eligible players standing on a block, sampled once per second. */
    public static void registerSurfaceBehavior(Identifier id, Identifier block, SurfaceBehavior callback) {
        FrontierExtensions.registerSurfaceBehavior(id, block, callback);
    }

    /**
     * Runs an active ability on the server thread if an equipped item or an owned world upgrade provides it.
     * Returns true when the callback ran successfully.
     */
    public static boolean tryActivateAbility(ServerPlayer player, Identifier ability) {
        Objects.requireNonNull(ability, "ability");
        var server = player.level().getServer();
        if (!server.isSameThread()) {
            throw new IllegalStateException("Activate Frontier abilities on the server thread.");
        }
        var frontier = FrontierServer.get(server);
        return frontier != null && frontier.tryActivateAbility(player, ability);
    }

    public enum Trigger { PASSIVE, ACTIVE }

    public enum Tier { BASIC, REINFORCED, ADVANCED, ENCHANTED, ANCIENT }

    public enum Branch { EXPANSION, MINING, AGRICULTURE, COMBAT, EXPLORATION, PROTECTION, DIMENSIONS, FORTUNE, AUTOMATION, MASTERY }

    @FunctionalInterface
    public interface Ability {
        void apply(AbilityContext context);
    }

    @FunctionalInterface
    public interface SurfaceBehavior {
        void apply(SurfaceContext context);
    }

    public record AbilityContext(ServerPlayer player, Identifier source) {}

    public record SurfaceContext(ServerPlayer player, BlockPos position, BlockState state) {}
}
