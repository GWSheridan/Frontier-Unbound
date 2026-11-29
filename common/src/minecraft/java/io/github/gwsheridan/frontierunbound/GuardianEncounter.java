package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.GuardianBalance;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;

final class GuardianEncounter implements FrontierEncounter {
    private static final int ARENA_RADIUS = 28;
    private static final int HEIGHT_LIMIT = 16;
    private static final int SIGNUP_TICKS = 90 * 20;
    private static final int FIGHT_TICKS = 6 * 60 * 20;

    private final MinecraftServer server;
    private final FrontierServer frontier;
    private Attempt attempt;

    GuardianEncounter(MinecraftServer server, FrontierServer frontier) {
        this.server = server;
        this.frontier = frontier;
    }

    boolean active() {
        return attempt != null;
    }

    @Override
    public Component open(ServerPlayer host) {
        if (active() || frontier.siege().active()) {
            throw new IllegalStateException("Finish or close the open encounter first.");
        }
        if (!eligible(host) || host.level() != server.overworld()
            || !FrontierServer.permitsInteraction(host.level(), host.blockPosition())) {
            throw new IllegalStateException("Open the Guardian encounter in unlocked Overworld territory in Survival or Adventure.");
        }
        if (server.overworld().getDifficulty() == Difficulty.PEACEFUL) {
            throw new IllegalStateException("Set Minecraft difficulty above Peaceful to fight the Guardian.");
        }
        attempt = new Attempt(host.blockPosition(), host.getDirection(), server.overworld().getGameTime() + SIGNUP_TICKS);
        for (var player : server.overworld().players()) {
            if (eligible(player) && inside(player, attempt)) {
                notify(player, message("invite"));
            }
        }
        return status();
    }

    @Override
    public Component join(ServerPlayer player) {
        var current = requireAttempt();
        if (current.boss != null) {
            throw new IllegalStateException("Guardian signup closed when the fight began.");
        }
        if (!eligible(player) || !inside(player, current)) {
            throw new IllegalStateException("Join from inside the Guardian arena in Survival or Adventure.");
        }
        current.defenders.add(player.getUUID());
        return message("joined");
    }

    @Override
    public Component leave(ServerPlayer player) {
        if (!removePlayer(player)) {
            throw new IllegalStateException("You have not joined the Guardian encounter.");
        }
        return message("left");
    }

    @Override
    public Component start() {
        var current = requireAttempt();
        if (current.boss != null) {
            throw new IllegalStateException("The Guardian is already awake.");
        }
        var level = server.overworld();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            throw new IllegalStateException("The Guardian cannot awaken on Minecraft Peaceful difficulty.");
        }
        var defenders = defenders();
        if (defenders.isEmpty()) {
            throw new IllegalStateException("At least one nearby player must run /frontier guardian join first.");
        }
        current.defenders.retainAll(defenders.stream().map(Entity::getUUID).toList());
        var boss = FrontierGuardian.type().create(level, EntitySpawnReason.COMMAND);
        if (boss == null || !findSite(current, boss, defenders)) {
            throw new IllegalStateException("The Guardian needs a clear three-by-three floor and four blocks of headroom within unlocked territory.");
        }
        var progress = frontier.progress();
        boss.prepare(GuardianBalance.plan(progress.settings(), progress.milestone(), defenders.size()));
        current.boss = boss;
        if (!level.addFreshEntity(boss)) {
            current.boss = null;
            boss.discard();
            throw new IllegalStateException("The Guardian could not spawn. Try another clear arena.");
        }
        current.deadline = level.getGameTime() + FIGHT_TICKS;
        defenders.forEach(current.bar::addPlayer);
        return message("started", defenders.size());
    }

    private boolean findSite(Attempt current, FrontierGuardian boss, List<ServerPlayer> defenders) {
        var level = server.overworld();
        var facing = current.facing;
        for (Direction edge : List.of(facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite())) {
            for (int distance : new int[] {8, 12}) {
                var column = current.center.relative(edge, distance);
                for (int offset : new int[] {0, 1, -1, 2, -2}) {
                    var feet = column.offset(0, offset, 0);
                    if (!level.isPositionEntityTicking(feet) || !hasFloor(feet)) {
                        continue;
                    }
                    boss.setPos(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
                    if (level.noCollision(boss)
                        && defenders.stream().noneMatch(player -> player.distanceToSqr(boss) < 12)) {
                        boss.setYRot(edge.getOpposite().toYRot());
                        boss.setYHeadRot(boss.getYRot());
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean hasFloor(BlockPos feet) {
        var level = server.overworld();
        for (BlockPos floor : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, -1, 1))) {
            if (!level.hasChunkAt(floor) || !FrontierServer.permitsInteraction(level, floor)
                || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                || !level.getFluidState(floor.above()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Component stop() {
        requireAttempt();
        finish("stopped", true);
        return message("stopped");
    }

    @Override
    public Component status() {
        var current = attempt;
        if (current == null) {
            return message("idle");
        }
        if (current.boss != null) {
            return message(current.boss.fractured() ? "bar_fractured" : "bar_awakened");
        }
        long remaining = current.deadline - server.overworld().getGameTime();
        var pos = current.center;
        return message("signup", pos.getX(), pos.getY(), pos.getZ(), defenders().size(), Math.max(0, (remaining + 19) / 20));
    }

    void tick() {
        var current = attempt;
        if (current == null) {
            return;
        }
        long now = server.overworld().getGameTime();
        if (now >= current.deadline) {
            finish(current.boss == null ? "signup_closed" : "timeout", true);
            return;
        }
        var boss = current.boss;
        if (boss == null) {
            return;
        }
        var defenders = defenders();
        for (UUID id : List.copyOf(current.defenders)) {
            var player = server.getPlayerList().getPlayer(id);
            if (!isDefender(player)) {
                current.defenders.remove(id);
                if (player != null) {
                    current.bar.removePlayer(player);
                    notify(player, message("withdrawn"));
                }
            }
        }
        if (defenders.isEmpty()) {
            finish("no_defenders", true);
            return;
        }
        if (boss.isRemoved() || !boss.isAlive() || !inside(boss, current)) {
            finish("lost_arena", true);
            return;
        }
        current.bar.setProgress(boss.getHealth() / boss.getMaxHealth());
        if (boss.fractured() && current.bar.getColor() != BossEvent.BossBarColor.PURPLE) {
            current.bar.setColor(BossEvent.BossBarColor.PURPLE);
            current.bar.setName(message("bar_fractured"));
        }
        if (now % 10 == 0 || !isDefender(boss.getTarget())) {
            boss.setTarget(defenders.stream().min(Comparator.comparingDouble(boss::distanceToSqr)).orElseThrow());
        }
    }

    boolean controls(FrontierGuardian boss) {
        return attempt != null && attempt.boss == boss && inside(boss, attempt);
    }

    boolean isDefender(Entity entity) {
        return attempt != null && entity instanceof ServerPlayer player && eligible(player)
            && attempt.defenders.contains(player.getUUID()) && inside(player, attempt);
    }

    List<ServerPlayer> defenders() {
        return server.getPlayerList().getPlayers().stream().filter(this::isDefender).toList();
    }

    void defeated(FrontierGuardian boss, DamageSource source) {
        if (!controls(boss) || !isDefender(source.getEntity())) {
            return;
        }
        var winners = defenders();
        finish(null, false);
        long reward = frontier.completeGuardian();
        var detail = reward > 0 ? message("victory_reward", reward) : message("victory");
        winners.forEach(player -> notify(player, detail));
    }

    void disconnected(ServerPlayer player) {
        removePlayer(player);
    }

    private boolean removePlayer(ServerPlayer player) {
        var current = attempt;
        if (current == null || !current.defenders.remove(player.getUUID())) {
            return false;
        }
        current.bar.removePlayer(player);
        if (current.boss != null && current.defenders.isEmpty()) {
            finish("no_defenders", true);
        }
        return true;
    }

    void shutdown() {
        if (active()) {
            finish(null, true);
        }
    }

    private void finish(String notice, boolean discardBoss) {
        var current = attempt;
        if (notice != null) {
            defenders().forEach(player -> notify(player, message(notice)));
        }
        attempt = null;
        current.bar.removeAllPlayers();
        if (discardBoss && current.boss != null) {
            current.boss.discard();
        }
    }

    private Attempt requireAttempt() {
        if (attempt == null) {
            throw new IllegalStateException("There is no open Guardian encounter.");
        }
        return attempt;
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    private boolean inside(Entity entity, Attempt current) {
        double dx = entity.getX() - current.center.getX() - .5;
        double dz = entity.getZ() - current.center.getZ() - .5;
        return entity.level() == server.overworld() && dx * dx + dz * dz <= ARENA_RADIUS * ARENA_RADIUS
            && Math.abs(entity.getY() - current.center.getY()) <= HEIGHT_LIMIT
            && FrontierServer.permitsInteraction(server.overworld(), entity.blockPosition());
    }

    private static Component message(String key, Object... arguments) {
        return Component.translatable("frontierunbound.guardian." + key, arguments);
    }

    private static void notify(ServerPlayer player, Component details) {
        player.sendOverlayMessage(FrontierNotice.message(message("title"), details));
    }

    private static final class Attempt {
        private final BlockPos center;
        private final Direction facing;
        private final Set<UUID> defenders = new LinkedHashSet<>();
        private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), message("bar_awakened"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        private FrontierGuardian boss;
        private long deadline;

        private Attempt(BlockPos center, Direction facing, long deadline) {
            this.center = center;
            this.facing = facing;
            this.deadline = deadline;
        }
    }
}
