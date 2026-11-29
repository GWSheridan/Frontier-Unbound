package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.SiegeRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FrontierSiege implements FrontierEncounter {
    private static final String MOB_TAG = "frontierunbound.siege";
    private static final int ARENA_RADIUS = 28;
    private static final int ARENA_HEIGHT = 16;
    private static final int SIGNUP_TICKS = 90 * 20;
    private static final int BETWEEN_WAVES_TICKS = 4 * 20;

    private final MinecraftServer server;
    private final FrontierServer frontier;
    private Encounter encounter;

    FrontierSiege(MinecraftServer server, FrontierServer frontier) {
        this.server = server;
        this.frontier = frontier;
    }

    @Override
    public Component open(ServerPlayer host) {
        if (encounter != null) {
            throw new IllegalStateException("A Frontier Siege is already open.");
        }
        if (frontier.guardian().active()) {
            throw new IllegalStateException("Close the Frontier Guardian encounter before opening a Siege.");
        }
        var level = server.overworld();
        var progress = frontier.progress();
        long now = level.getGameTime();
        if (now < progress.siegeReadyAt()) {
            throw new IllegalStateException("The Frontier Siege is still on cooldown.");
        }
        if (!eligible(host) || host.level() != level || !FrontierServer.permitsInteraction(level, host.blockPosition())) {
            throw new IllegalStateException("Open the Siege as a Survival or Adventure player in unlocked Overworld territory.");
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            throw new IllegalStateException("The Siege requires hostile mobs. Set Minecraft difficulty above Peaceful.");
        }
        var center = host.blockPosition();
        encounter = new Encounter(center, progress.settings().siege(), now + SIGNUP_TICKS);
        if (spawnSites(encounter, 1).isEmpty()) {
            encounter = null;
            throw new IllegalStateException("Choose open, solid ground with room for Siege mobs at least six blocks away.");
        }
        announce(level.players().stream().filter(player -> available(player, encounter)).toList(),
            message(encounter.rules.allowBaseDamage() ? "invite_damage" : "invite"));
        return status();
    }

    @Override
    public Component join(ServerPlayer player) {
        var event = requireEncounter();
        if (event.plan != null) {
            throw new IllegalStateException("Signup closed when the Siege started.");
        }
        if (!available(player, event)) {
            throw new IllegalStateException("Join from inside the Siege area in Survival or Adventure.");
        }
        event.players.add(player.getUUID());
        return message(event.rules.allowBaseDamage() ? "joined_damage" : "joined");
    }

    @Override
    public Component leave(ServerPlayer player) {
        if (!removePlayer(player)) {
            throw new IllegalStateException("You have not joined this Siege.");
        }
        return message("left");
    }

    private boolean removePlayer(ServerPlayer player) {
        var event = encounter;
        if (event == null || !event.players.remove(player.getUUID())) {
            return false;
        }
        event.bar.removePlayer(player);
        if (event.plan != null && event.players.isEmpty()) {
            finish("no_defenders", false);
        }
        return true;
    }

    void disconnected(ServerPlayer player) {
        removePlayer(player);
    }

    @Override
    public Component start() {
        var event = requireEncounter();
        if (event.plan != null) {
            throw new IllegalStateException("The Frontier Siege is already underway.");
        }
        if (server.overworld().getDifficulty() == Difficulty.PEACEFUL) {
            throw new IllegalStateException("The Siege cannot start on Minecraft Peaceful difficulty.");
        }
        event.players.removeIf(id -> !available(server.getPlayerList().getPlayer(id), event));
        if (event.players.isEmpty()) {
            throw new IllegalStateException("At least one nearby player must run /frontier siege join before starting.");
        }
        var progress = frontier.progress();
        var plan = SiegeRules.plan(progress.settings(), progress.milestone(), event.players.size());
        var sites = spawnSites(event, plan.mobs(1));
        if (sites.size() < plan.mobs(1)) {
            throw new IllegalStateException("This arena does not have enough clear ground for the first wave.");
        }
        event.plan = plan;
        event.deadline = server.overworld().getGameTime() + event.rules.timeLimitSeconds() * 20L;
        if (!spawnWave(event, sites)) {
            finish("lost_arena", false);
            throw new IllegalStateException("The first wave could not spawn. The Siege was cleared.");
        }
        participants(event).forEach(event.bar::addPlayer);
        return message("started", event.players.size(), plan.waves());
    }

    @Override
    public Component stop() {
        requireEncounter();
        finish("stopped", false);
        return message("stopped");
    }

    @Override
    public Component status() {
        var event = encounter;
        long now = server.overworld().getGameTime();
        if (event == null) {
            long remaining = frontier.progress().siegeReadyAt() - now;
            return remaining > 0 ? message("cooldown", seconds(remaining)) : message("idle");
        }
        if (event.plan == null) {
            return message(event.rules.allowBaseDamage() ? "signup_damage" : "signup",
                event.center.getX(), event.center.getY(), event.center.getZ(), event.players.size(),
                seconds(event.deadline - now));
        }
        return event.mobs.isEmpty() && event.nextWaveAt > now
            ? message("break", event.wave + 1, event.plan.waves())
            : message("wave", event.wave, event.plan.waves(), event.mobs.size());
    }

    void tick() {
        var event = encounter;
        if (event == null) {
            return;
        }
        var level = server.overworld();
        long now = level.getGameTime();
        if (now >= event.deadline) {
            finish(event.plan == null ? "signup_closed" : "timeout", false);
            return;
        }
        if (event.plan == null) {
            return;
        }
        for (UUID id : List.copyOf(event.players)) {
            var player = server.getPlayerList().getPlayer(id);
            if (!available(player, event)) {
                event.players.remove(id);
                if (player != null) {
                    event.bar.removePlayer(player);
                    announce(List.of(player), message("withdrawn"));
                }
            }
        }
        if (event.players.isEmpty()) {
            finish("no_defenders", false);
            return;
        }
        if (event.mobs.values().stream().anyMatch(mob -> mob.isRemoved() || !inside(mob, event))) {
            finish("lost_arena", false);
            return;
        }
        if (event.mobs.isEmpty()) {
            if (now >= event.nextWaveAt) {
                var sites = spawnSites(event, event.plan.mobs(event.wave + 1));
                if (sites.size() < event.plan.mobs(event.wave + 1) || !spawnWave(event, sites)) {
                    finish("lost_arena", false);
                }
            }
        } else if (now % 10 == 0) {
            var defenders = participants(event);
            event.mobs.values().forEach(mob -> {
                if (!(mob.getTarget() instanceof ServerPlayer player) || !isDefender(player, event)) {
                    mob.setTarget(defenders.stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null));
                }
            });
        }
    }

    void defeated(LivingEntity mob, DamageSource source) {
        var event = encounter;
        if (event == null || event.plan == null || event.mobs.get(mob.getUUID()) != mob) {
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer player) || !isDefender(player, event)) {
            finish("lost_arena", false);
            return;
        }
        event.mobs.remove(mob.getUUID());
        if (event.mobs.isEmpty() && event.wave == event.plan.waves()) {
            finish("victory", true);
        } else if (event.mobs.isEmpty()) {
            event.nextWaveAt = server.overworld().getGameTime() + BETWEEN_WAVES_TICKS;
            event.bar.setName(message("bar_break", event.wave + 1, event.plan.waves()));
            event.bar.setProgress(0);
        } else {
            updateBar(event);
        }
    }

    void shutdown() {
        var event = encounter;
        encounter = null;
        if (event != null) {
            clear(event);
        }
    }

    boolean active() {
        return encounter != null;
    }

    private boolean spawnWave(Encounter event, List<BlockPos> sites) {
        event.wave++;
        int index = 0;
        for (BlockPos site : sites) {
            var mob = EntityTypes.HUSK.create(server.overworld(), EntitySpawnReason.COMMAND);
            if (mob == null) {
                return false;
            }
            mob.addTag(MOB_TAG);
            mob.setPos(site.getX() + .5, site.getY(), site.getZ() + .5);
            mob.setPersistenceRequired();
            mob.setCanPickUpLoot(false);
            mob.setCanBreakDoors(event.rules.allowBaseDamage());
            mob.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(0);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(18 + 2 * (event.wave - 1) + event.plan.tier());
            mob.setHealth(mob.getMaxHealth());
            if (event.wave >= 2 && index++ % 3 == 0) {
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            }
            if (!server.overworld().addFreshEntity(mob)) {
                mob.discard();
                return false;
            }
            event.mobs.put(mob.getUUID(), mob);
        }
        updateBar(event);
        return true;
    }

    private List<BlockPos> spawnSites(Encounter event, int needed) {
        var level = server.overworld();
        var columns = new ArrayList<BlockPos>();
        for (int x = -18; x <= 18; x += 2) {
            for (int z = -18; z <= 18; z += 2) {
                int distance = x * x + z * z;
                if (distance >= 36 && distance <= 324) {
                    columns.add(event.center.offset(x, 0, z));
                }
            }
        }
        // Minecraft's world random keeps the spawn side unpredictable while the search stays bounded.
        for (int i = columns.size() - 1; i > 0; i--) {
            java.util.Collections.swap(columns, i, level.getRandom().nextInt(i + 1));
        }
        var sites = new ArrayList<BlockPos>();
        var defenders = participants(event);
        for (BlockPos column : columns) {
            if (!level.isPositionEntityTicking(column) || !FrontierServer.permitsInteraction(level, column)) {
                continue;
            }
            for (int dy = 3; dy >= -3; dy--) {
                var pos = column.offset(0, dy, 0);
                if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    && defenders.stream().noneMatch(player -> player.distanceToSqr(
                        pos.getX() + .5, pos.getY(), pos.getZ() + .5) < 16)) {
                    sites.add(pos);
                    if (sites.size() == needed) {
                        return sites;
                    }
                    break;
                }
            }
        }
        return sites;
    }

    private void finish(String result, boolean victory) {
        var event = encounter;
        encounter = null;
        clear(event);
        if (victory) {
            long reward = frontier.completeSiege(server.overworld().getGameTime(), event.rules);
            announce(participants(event), reward > 0 ? message("victory_reward", reward) : message("victory"));
        } else {
            announce(participants(event), message(result));
        }
    }

    private static void clear(Encounter event) {
        event.bar.removeAllPlayers();
        event.mobs.values().forEach(Entity::discard);
        event.mobs.clear();
    }

    private List<ServerPlayer> participants(Encounter event) {
        return server.getPlayerList().getPlayers().stream().filter(player -> event.players.contains(player.getUUID())).toList();
    }

    private static void updateBar(Encounter event) {
        event.bar.setName(message("bar_wave", event.wave, event.plan.waves(), event.mobs.size()));
        event.bar.setProgress((float) event.mobs.size() / event.plan.mobs(event.wave));
    }

    private static boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    private boolean available(ServerPlayer player, Encounter event) {
        return eligible(player) && inside(player, event);
    }

    private boolean inside(Entity entity, Encounter event) {
        double dx = entity.getX() - (event.center.getX() + .5);
        double dz = entity.getZ() - (event.center.getZ() + .5);
        return entity.level() == server.overworld() && dx * dx + dz * dz <= ARENA_RADIUS * ARENA_RADIUS
            && Math.abs(entity.getY() - event.center.getY()) <= ARENA_HEIGHT
            && FrontierServer.permitsInteraction(server.overworld(), entity.blockPosition());
    }

    private boolean isDefender(ServerPlayer player, Encounter event) {
        return event.players.contains(player.getUUID()) && available(player, event);
    }

    private Encounter requireEncounter() {
        if (encounter == null) {
            throw new IllegalStateException("There is no open Frontier Siege.");
        }
        return encounter;
    }

    public static boolean isMob(Entity entity) {
        return entity instanceof Husk && entity.entityTags().contains(MOB_TAG);
    }

    public static boolean canTarget(Entity mob, LivingEntity target) {
        if (!isMob(mob) || target == null) {
            return true;
        }
        var frontier = mob.level() instanceof ServerLevel level ? FrontierServer.get(level.getServer()) : null;
        return frontier != null && frontier.siege().canFight(mob, target);
    }

    private boolean canFight(Entity mob, Entity target) {
        var event = encounter;
        return event != null && event.mobs.get(mob.getUUID()) == mob && inside(mob, event)
            && target instanceof ServerPlayer player && isDefender(player, event);
    }

    public static boolean allowsDamage(ServerLevel level, LivingEntity target, DamageSource source) {
        Entity attacker = source.getEntity();
        if (isMob(attacker) || isMob(source.getDirectEntity())) {
            return canTarget(isMob(attacker) ? attacker : source.getDirectEntity(), target);
        }
        if (isMob(target)) {
            var frontier = FrontierServer.get(level.getServer());
            return frontier != null && frontier.siege().canFight(target, attacker);
        }
        return true;
    }

    public static boolean protectsBlocks(Entity entity, ServerLevel level, BlockPos pos) {
        if (!isMob(entity)) {
            return false;
        }
        var frontier = FrontierServer.get(level.getServer());
        var event = frontier == null ? null : frontier.siege().encounter;
        return event == null || !event.rules.allowBaseDamage() || !FrontierServer.permitsInteraction(level, pos);
    }

    private static long seconds(long ticks) {
        return Math.max(0, (ticks + 19) / 20);
    }

    private static Component message(String key, Object... arguments) {
        return Component.translatable("frontierunbound.siege." + key, arguments);
    }

    private static void announce(List<ServerPlayer> players, Component detail) {
        var notice = FrontierNotice.message(message("title"), detail);
        players.forEach(player -> player.sendOverlayMessage(notice));
    }

    private static final class Encounter {
        private final BlockPos center;
        private final SiegeRules rules;
        private final Set<UUID> players = new LinkedHashSet<>();
        private final Map<UUID, Husk> mobs = new LinkedHashMap<>();
        private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), message("title"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        private SiegeRules.Plan plan;
        private long deadline;
        private long nextWaveAt;
        private int wave;

        private Encounter(BlockPos center, SiegeRules rules, long deadline) {
            this.center = center;
            this.rules = rules;
            this.deadline = deadline;
        }
    }
}
