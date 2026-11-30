package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.api.FrontierApi;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.slf4j.LoggerFactory;

/** Connects the public registrations to one world's authoritative server state. */
public final class FrontierExtensions {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(FrontierServer.MOD_ID);
    private static final Map<Identifier, RegisteredAbility> ABILITIES = new TreeMap<>();
    private static final Map<Identifier, Equipment> EQUIPMENT = new TreeMap<>();
    private static final Map<Identifier, Upgrade> UPGRADES = new TreeMap<>();
    private static final Map<Identifier, Surface> SURFACES = new TreeMap<>();
    private static boolean frozen;

    private final Set<Identifier> failedAbilities = new HashSet<>();
    private final Set<Identifier> runningAbilities = new HashSet<>();
    private final Set<Identifier> failedSurfaces = new HashSet<>();

    FrontierExtensions() {
        synchronized (FrontierExtensions.class) {
            frozen = true;
        }
    }

    public static synchronized void registerAbility(Identifier id, FrontierApi.Trigger trigger, FrontierApi.Ability callback) {
        register(ABILITIES, id, new RegisteredAbility(Objects.requireNonNull(trigger), Objects.requireNonNull(callback)));
    }

    public static synchronized void registerEquipment(Identifier id, Identifier item, EquipmentSlot slot, Identifier ability) {
        register(EQUIPMENT, id, new Equipment(Objects.requireNonNull(item), Objects.requireNonNull(slot), Objects.requireNonNull(ability)));
    }

    public static synchronized void registerUpgrade(Identifier id, String name, FrontierApi.Branch branch, FrontierApi.Tier tier,
                                                     long price, List<String> prerequisites, Identifier ability) {
        var definition = new UpgradeDefinition(id.toString(), name, UpgradeDefinition.Branch.valueOf(branch.name()),
            NexusTier.valueOf(tier.name()), price, UpgradeDefinition.Effect.ADDON_ABILITY, 1, prerequisites);
        register(UPGRADES, id, new Upgrade(definition, Objects.requireNonNull(ability)));
    }

    static synchronized boolean hasRegisteredUpgrade(Identifier id) {
        return UPGRADES.containsKey(id);
    }

    public static synchronized void registerSurfaceBehavior(Identifier id, Identifier block, FrontierApi.SurfaceBehavior callback) {
        register(SURFACES, id, new Surface(Objects.requireNonNull(block), Objects.requireNonNull(callback)));
    }

    private static <T> void register(Map<Identifier, T> registry, Identifier id, T definition) {
        Objects.requireNonNull(id, "registration ID");
        if (frozen) {
            throw new IllegalStateException("Register Frontier extensions before the first world starts.");
        }
        if (registry.putIfAbsent(id, definition) != null) {
            throw new IllegalArgumentException("Duplicate Frontier extension registration: " + id);
        }
    }

    boolean installUpgrades(WorldProgress progress) {
        if (UPGRADES.isEmpty()) {
            return false;
        }
        var available = new HashSet<String>();
        progress.settings().upgrades().forEach(definition -> available.add(definition.id()));
        var pending = new ArrayList<>(UPGRADES.values());
        pending.removeIf(upgrade -> available.contains(upgrade.definition().id()));
        var additional = new ArrayList<UpgradeDefinition>();
        boolean added;
        do {
            added = false;
            var candidates = pending.iterator();
            while (candidates.hasNext() && available.size() < UpgradeDefinition.MAX_UPGRADES) {
                var upgrade = candidates.next();
                var definition = upgrade.definition();
                if (ABILITIES.containsKey(upgrade.ability()) && available.containsAll(definition.requires())) {
                    additional.add(definition);
                    available.add(definition.id());
                    candidates.remove();
                    added = true;
                }
            }
        } while (added && !pending.isEmpty());
        for (var upgrade : pending) {
            LOG.warn("Skipping Frontier upgrade {}. Check its ability, prerequisites, and the {}-upgrade limit.",
                upgrade.definition().id(), UpgradeDefinition.MAX_UPGRADES);
        }
        progress.appendUpgradeDefinitions(additional);
        return !additional.isEmpty();
    }

    boolean available(UpgradeDefinition definition) {
        if (definition.effect() != UpgradeDefinition.Effect.ADDON_ABILITY) {
            return true;
        }
        var upgrade = UPGRADES.get(Identifier.parse(definition.id()));
        return upgrade != null && ABILITIES.containsKey(upgrade.ability()) && !failedAbilities.contains(upgrade.ability());
    }

    void tick(ServerPlayer player, WorldProgress progress) {
        if (!ABILITIES.isEmpty()) {
            for (var source : sources(player, progress).entrySet()) {
                invoke(player, source.getKey(), source.getValue(), FrontierApi.Trigger.PASSIVE);
            }
        }
        if (SURFACES.isEmpty() || !player.onGround()) {
            return;
        }
        var level = player.level();
        var pos = player.getOnPos().immutable();
        if (!level.hasChunkAt(pos) || !FrontierServer.permitsInteraction(level, pos)) {
            return;
        }
        var state = level.getBlockState(pos);
        var block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        for (var entry : SURFACES.entrySet()) {
            var surface = entry.getValue();
            if (surface.block().equals(block) && !failedSurfaces.contains(entry.getKey())) {
                try {
                    surface.callback().apply(new FrontierApi.SurfaceContext(player, pos, state));
                } catch (RuntimeException error) {
                    failedSurfaces.add(entry.getKey());
                    LOG.error("Disabled failing Frontier surface callback {} for this world session", entry.getKey(), error);
                }
            }
        }
    }

    boolean activate(ServerPlayer player, WorldProgress progress, Identifier ability) {
        var registration = ABILITIES.get(ability);
        if (registration == null || registration.trigger() != FrontierApi.Trigger.ACTIVE) {
            return false;
        }
        var source = sources(player, progress).get(ability);
        return source != null && invoke(player, ability, source, FrontierApi.Trigger.ACTIVE);
    }

    private static Map<Identifier, Identifier> sources(ServerPlayer player, WorldProgress progress) {
        var sources = new LinkedHashMap<Identifier, Identifier>();
        for (var entry : EQUIPMENT.entrySet()) {
            var equipment = entry.getValue();
            var stack = player.getItemBySlot(equipment.slot());
            if (!stack.isEmpty() && equipment.item().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                sources.putIfAbsent(equipment.ability(), entry.getKey());
            }
        }
        for (var entry : UPGRADES.entrySet()) {
            String id = entry.getValue().definition().id();
            if (progress.ownsUpgrade(id) && progress.upgrade(id).effect() == UpgradeDefinition.Effect.ADDON_ABILITY) {
                sources.putIfAbsent(entry.getValue().ability(), entry.getKey());
            }
        }
        return sources;
    }

    private boolean invoke(ServerPlayer player, Identifier id, Identifier source, FrontierApi.Trigger trigger) {
        var ability = ABILITIES.get(id);
        if (ability == null || ability.trigger() != trigger || failedAbilities.contains(id) || !runningAbilities.add(id)) {
            return false;
        }
        try {
            ability.callback().apply(new FrontierApi.AbilityContext(player, source));
            return true;
        } catch (RuntimeException error) {
            failedAbilities.add(id);
            LOG.error("Disabled failing Frontier ability {} for this world session", id, error);
            return false;
        } finally {
            runningAbilities.remove(id);
        }
    }

    private record RegisteredAbility(FrontierApi.Trigger trigger, FrontierApi.Ability callback) {}

    private record Equipment(Identifier item, EquipmentSlot slot, Identifier ability) {}

    private record Upgrade(UpgradeDefinition definition, Identifier ability) {}

    private record Surface(Identifier block, FrontierApi.SurfaceBehavior callback) {}
}
