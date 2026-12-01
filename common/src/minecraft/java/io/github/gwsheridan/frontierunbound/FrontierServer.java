package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.CompetitiveProgress;
import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge.Trigger;
import io.github.gwsheridan.frontierunbound.progression.HybridProgress.Reward;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Activity;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Rank;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import io.github.gwsheridan.frontierunbound.progression.SiegeRules;
import io.github.gwsheridan.frontierunbound.progression.TeamLedger;
import io.github.gwsheridan.frontierunbound.progression.SurvivalGoal;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition;
import io.github.gwsheridan.frontierunbound.progression.WorldAdvancements;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FrontierServer {
    public static final String MOD_ID = "frontierunbound";
    private static final TagKey<Block> FORTUNE_ORES =
        TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "fortune_ores"));
    private static final TagKey<Block> CHALLENGE_ORES =
        TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "challenge_ores"));
    private static final TagKey<Block> CHALLENGE_NETHER_ORES =
        TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "challenge_nether_ores"));
    private static final String RAW_IRON_SMELTING = "minecraft:iron_ingot_from_smelting_raw_iron";
    private static final int WAYSTONE_DISTANCE = 32;
    private static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    private static final Path SERVER_SETTINGS = Path.of("config", MOD_ID + ".json");
    private static final Map<MinecraftServer, FrontierServer> SESSIONS = new IdentityHashMap<>();
    private static final int SAVE_INTERVAL = 200;
    private static final int SPAWN_SEARCH_RADIUS = 12;
    private final MinecraftServer server;
    private final FrontierExtensions extensions = new FrontierExtensions();
    private final DatapackBlockRewards datapackBlockRewards = new DatapackBlockRewards();
    private final FrontierDimensionTravel travel;
    private final FrontierSiege siege;
    private final GuardianEncounter guardian;
    private final Path save;
    private final boolean newWorld;
    private final Map<UUID, Observation> lastObserved = new HashMap<>();
    private final Map<UUID, FrontierDashboardPayload> lastDashboard = new HashMap<>();
    private final Map<UUID, NexusAccess> lastNexus = new HashMap<>();
    private final Map<UUID, SafePosition> lastInside = new HashMap<>();
    private final Map<Integer, ReachBoundary> reachBoundaries = new HashMap<>();
    private final Map<UUID, Integer> lastReach = new HashMap<>();
    private final Set<AdvancementClaim> pendingAdvancementRewards = new LinkedHashSet<>();
    private WorldProgress progress;
    private String loadError;
    private boolean dirty;
    private boolean saveFailed;

    private FrontierServer(MinecraftServer server) {
        this.server = server;
        this.travel = new FrontierDimensionTravel(server);
        this.siege = new FrontierSiege(server, this);
        this.guardian = new GuardianEncounter(server, this);
        this.save = server.getWorldPath(LevelResource.DATA).resolve(MOD_ID).resolve("progression.json");
        this.newWorld = isNewWorld(server);
        if (!Files.notExists(save)) {
            try {
                progress = ProgressFiles.readWorld(save);
                dirty = extensions.installUpgrades(progress);
            } catch (IOException e) {
                loadError = "Saved Frontier progression could not be read. See the server log.";
                LOG.error("Failed to read Frontier data at {}", save, e);
            }
        }
    }

    private static boolean isNewWorld(MinecraftServer server) {
        if (server.getWorldData().overworldData().isInitialized()) {
            return false;
        }
        Path root = server.getWorldPath(LevelResource.ROOT);
        Path overworld = DimensionType.getStorageFolder(Level.OVERWORLD, root);
        // The dedicated server writes level.dat before it initializes the spawn.
        for (Path regions : new Path[] {overworld.resolve("region"), root.resolve("region")}) {
            if (!Files.notExists(regions)) {
                try (var entries = Files.newDirectoryStream(regions, "*.mca")) {
                    if (entries.iterator().hasNext()) {
                        return false;
                    }
                } catch (IOException e) {
                    LOG.warn("Could not verify that {} has no existing terrain", regions, e);
                    return false;
                }
            }
        }
        return true;
    }

    public static void starting(MinecraftServer server) {
        SESSIONS.put(server, new FrontierServer(server));
    }

    public static void started(MinecraftServer server) {
        FrontierServer frontier = SESSIONS.computeIfAbsent(server, FrontierServer::new);
        frontier.datapackBlockRewards.refresh(server.getResourceManager());
        if (frontier.progress != null) {
            frontier.applyBorder(false);
            frontier.travel.applyBorders(frontier.progress);
            var chunks = frontier.progress.chunkMap();
            String territory = frontier.progress.bounds() == null ? Integer.toString(frontier.progress.width())
                : frontier.progress.width() + " × " + frontier.progress.depth();
            if (chunks != null) {
                LOG.info("Frontier progression restored with {} unlocked chunks and {} FXP", chunks.size(), frontier.progress.earnedXp());
            } else {
                LOG.info("Frontier progression restored at {} blocks and {} FXP", territory, frontier.progress.earnedXp());
            }
        } else if (frontier.newWorld && frontier.loadError == null && !server.getWorldData().isDebugWorld()) {
            try {
                frontier.activate(false);
            } catch (IOException | IllegalStateException e) {
                LOG.warn("Frontier activation is pending. {}", e.getMessage());
            }
        }
    }

    public static void stopping(MinecraftServer server) {
        FrontierServer frontier = SESSIONS.get(server);
        if (frontier != null) {
            frontier.siege.shutdown();
            frontier.guardian.shutdown();
            frontier.retryAdvancementRewards();
            frontier.flush();
        }
    }

    public static void stopped(MinecraftServer server) {
        SESSIONS.remove(server);
    }

    public static FrontierServer get(MinecraftServer server) {
        return SESSIONS.get(server);
    }

    FrontierSiege siege() {
        return siege;
    }

    GuardianEncounter guardian() {
        return guardian;
    }

    public WorldProgress progress() {
        return progress;
    }

    public String loadError() {
        return loadError;
    }

    boolean saveFailed() {
        return saveFailed;
    }

    public void activate(boolean confirmed) throws IOException {
        if (loadError != null) {
            throw new IllegalStateException(loadError);
        }
        if (progress != null) {
            throw new IllegalStateException("Frontier progression is already active.");
        }
        if (!newWorld && !confirmed) {
            throw new IllegalStateException("Activating Frontier will restrict access to existing builds. Use /frontier admin activate confirm to proceed.");
        }
        FrontierSettings settings = readActivationSettings();
        ServerLevel level = server.overworld();
        var border = level.getWorldBorder();
        if (!confirmed && border.getSize() < FrontierSettings.VANILLA_WIDTH) {
            throw new IllegalStateException("The Overworld already has a custom border. Activation requires confirmation.");
        }
        BlockPos pos = findOrigin(level);
        if (pos == null) {
            throw new IllegalStateException("No dry, solid starting column was found near the Overworld spawn. Move the world spawn to safe ground and retry.");
        }
        WorldProgress activation = WorldProgress.start(settings, new WorldProgress.Origin(pos.getX(), pos.getY(), pos.getZ()));
        extensions.installUpgrades(activation);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            double radius = settings.startingWidth() / 2.0;
            boolean inside = !activation.customTerritory()
                ? Math.abs(player.getX() - (pos.getX() + 0.5)) < radius && Math.abs(player.getZ() - (pos.getZ() + 0.5)) < radius
                : activation.contains(player.getX(), player.getZ());
            if (player.level() != level || !inside) {
                throw new IllegalStateException("Every online player must be inside the starting territory before activation. Proposed centre: "
                    + pos.toShortString());
            }
        }
        ProgressFiles.writeWorld(save, activation);
        progress = activation;
        if (newWorld) {
            level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, pos, 0, 0));
        }
        applyBorder(false);
        server.getPlayerList().getPlayers().forEach(this::onJoin);
        LOG.info("Frontier activated at {} with {} difficulty and width {}", pos.toShortString(),
            settings.difficultyChoice(), progress.width());
    }

    public static FrontierSettings readSettings() throws IOException {
        if (!Files.notExists(SERVER_SETTINGS)) {
            return ProgressFiles.readSettings(SERVER_SETTINGS);
        }
        try (var input = Objects.requireNonNull(FrontierServer.class.getResourceAsStream("/data/frontierunbound/default-settings.json"));
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return ProgressFiles.readSettings(reader);
        }
    }

    public static Path worldSetupFile(Path dataDirectory) {
        return dataDirectory.resolve(MOD_ID).resolve("world-setup.json");
    }

    FrontierSettings readActivationSettings() throws IOException {
        FrontierSettings settings;
        try {
            settings = readSettings();
        } catch (IOException e) {
            throw new IOException("Server preset · " + e.getMessage(), e);
        }
        Path setup = worldSetupFile(server.getWorldPath(LevelResource.DATA));
        if (!Files.notExists(setup)) {
            try {
                settings = settings.applyWorldSetup(ProgressFiles.readSettings(setup));
            } catch (IOException e) {
                throw new IOException("World setup preset · " + e.getMessage(), e);
            }
        }
        try {
            return FrontierDatapackSettings.load(server.getResourceManager()).apply(settings, server);
        } catch (IOException e) {
            throw new IOException("Datapack settings · " + e.getMessage(), e);
        }
    }

    public Path writePreset() throws IOException {
        if (progress == null && loadError != null) {
            throw new IOException(loadError);
        }
        Path output = save.resolveSibling("exported-settings.json");
        ProgressFiles.writeSettings(output, progress == null ? readActivationSettings() : progress.settings());
        return server.getWorldPath(LevelResource.ROOT).relativize(output);
    }

    public Path backup() throws IOException {
        if (progress == null) {
            throw new IllegalStateException("No readable Frontier progression is active.");
        }
        String timestamp = Instant.now().toString().replace(':', '-');
        Path backup = save.resolveSibling("backups").resolve("progression-" + timestamp + ".json");
        ProgressFiles.writeWorld(backup, progress);
        return server.getWorldPath(LevelResource.ROOT).relativize(backup);
    }

    private static BlockPos findOrigin(ServerLevel level) {
        BlockPos anchor = level.getRespawnData().pos();
        if (safeStanding(level, anchor)) {
            return anchor;
        }
        for (BlockPos candidate : BlockPos.spiralAround(anchor, SPAWN_SEARCH_RADIUS, Direction.EAST, Direction.SOUTH)) {
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate);
            if (safeStanding(level, surface)) {
                return surface;
            }
        }
        return null;
    }

    private static boolean safeStanding(ServerLevel level, BlockPos pos) {
        BlockPos ground = pos.below();
        BlockState support = level.getBlockState(ground);
        return level.isInWorldBounds(pos.above()) && level.getBlockState(pos).isAir()
            && level.getBlockState(pos.above()).isAir() && support.getFluidState().isEmpty()
            && support.isFaceSturdy(level, ground, Direction.UP)
            && !support.is(Blocks.MAGMA_BLOCK) && !support.is(Blocks.CACTUS)
            && !support.is(Blocks.CAMPFIRE) && !support.is(Blocks.SOUL_CAMPFIRE);
    }

    public BlockPos spawnOverride(ServerLevel level) {
        if (progress == null || level != server.overworld()) {
            return null;
        }
        var origin = progress.origin();
        BlockPos column = new BlockPos(origin.x(), origin.y(), origin.z());
        if (safeStanding(level, column)) {
            return column;
        }
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        return safeStanding(level, surface) ? surface : null;
    }

    private void applyBorder(boolean animate) {
        ServerLevel level = server.overworld();
        var border = level.getWorldBorder();
        var bounds = progress.bounds();
        var origin = progress.origin();
        var map = progress.chunkMap();
        var chunks = map == null ? null : new ChunkBoundary(origin.x(), origin.z(), map.territory());
        if (chunks != null) {
            bounds = chunks.bootstrapBounds();
        }
        FrontierBorder.apply(border, bounds, chunks);
        if (bounds != null) {
            border.setCenter((bounds.minX() + bounds.maxX()) / 2.0, (bounds.minZ() + bounds.maxZ()) / 2.0);
            border.setSize(Math.max(bounds.width(), bounds.depth()));
            return;
        }
        if (chunks != null) {
            border.setCenter(0, 0);
            border.setSize(FrontierSettings.VANILLA_WIDTH);
            return;
        }
        int width = progress.width();
        boolean full = width == FrontierSettings.VANILLA_WIDTH;
        border.setCenter(full ? 0 : origin.x() + 0.5, full ? 0 : origin.z() + 0.5);
        if (animate && !full && progress.settings().animationTicks() > 0 && width > border.getSize()) {
            long now = level.getGameTime();
            border.lerpSizeBetween(border.getSize(), width, progress.settings().animationTicks(), now);
        } else {
            border.setSize(width);
        }
    }

    public void onJoin(ServerPlayer player) {
        boolean synced = syncDashboard(player, progress == null ? null : ProgressOverview.from(progress));
        if (progress == null) {
            return;
        }
        if ((progress.customTerritory() || FrontierDimensionTravel.active(progress) || restrictedReach()) && !synced) {
            player.connection.disconnect(Component.translatableWithFallback("frontierunbound.territory.client_required",
                "Install a compatible Frontier Unbound client to join this world."));
            return;
        }
        dirty |= progress.teams().refreshName(player.getUUID(), player.getScoreboardName());
        dirty |= progress.competitive().recordPlayer(player.getUUID(), player.getScoreboardName(), eligible(player));
        if (restrictedReach()) {
            lastReach.put(player.getUUID(), progress.playerReach(player.getUUID()));
            keepInside(player);
        }
        if (progress.settings().starterKit() && Math.max(progress.width(), progress.depth()) < 16 && eligible(player)
            && progress.claim("starter/" + player.getUUID())) {
            dirty = true;
            for (ItemStack stack : new ItemStack[] {new ItemStack(Items.WOODEN_PICKAXE), new ItemStack(Items.WOODEN_AXE),
                new ItemStack(Items.OAK_LOG, 4), new ItemStack(Items.BREAD, 4), new ItemStack(Items.TORCH, 4)}) {
                player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            }
        }
        syncAdvancements(player);
        grantDimensionVisit(player);
    }

    public void onLeave(ServerPlayer player) {
        siege.disconnected(player);
        guardian.disconnected(player);
        lastObserved.remove(player.getUUID());
        lastDashboard.remove(player.getUUID());
        lastNexus.remove(player.getUUID());
        lastInside.remove(player.getUUID());
        lastReach.remove(player.getUUID());
        travel.removePlayer(player);
    }

    public void tick() {
        datapackBlockRewards.refresh(server.getResourceManager());
        int tick = server.getTickCount();
        boolean observeBiomes = tick % 20 == 0;
        var online = server.getPlayerList().getPlayers();
        if (progress != null) {
            if (progress.customTerritory() || FrontierDimensionTravel.active(progress) || restrictedReach()) {
                online.forEach(this::keepInside);
            }
            siege.tick();
            guardian.tick();
            for (ServerPlayer player : online) {
                if (!eligible(player)) {
                    continue;
                }
                if (player.level() == server.overworld()) {
                    SurvivalAdvancements.observedTravel(player);
                }
                if (observeBiomes) {
                    observe(player);
                    if (player.isAlive() && inTerritory(player.level(), player.blockPosition())) {
                        extensions.tick(player, progress);
                    }
                }
            }
        }
        if (observeBiomes && !online.isEmpty()) {
            var overview = progress == null ? null : ProgressOverview.from(progress);
            if (progress != null && progress.competitive().format() == CompetitiveProgress.Format.PLAYERS) {
                for (var player : online) {
                    dirty |= progress.competitive().recordPlayer(player.getUUID(), player.getScoreboardName(), eligible(player));
                }
            }
            online.forEach(player -> syncDashboard(player, overview));
            if (restrictedReach()) {
                online.forEach(this::noticeReach);
            }
        }
        if (progress != null && tick % SAVE_INTERVAL == 0) {
            retryAdvancementRewards();
            flush();
        }
    }

    public boolean tryActivateAbility(ServerPlayer player, Identifier ability) {
        return progress != null && player.level().getServer() == server && player.isAlive() && eligible(player)
            && inTerritory(player.level(), player.blockPosition()) && extensions.activate(player, progress, ability);
    }

    private void keepInside(ServerPlayer player) {
        UUID id = player.getUUID();
        ServerLevel level = player.level();
        boolean overworld = level == server.overworld();
        String idKey = FrontierDimensionTravel.id(level);
        boolean managed = progress.settings().dimensions().rule(idKey) != null;
        boolean reachRestricted = overworld && restrictedReach() && eligible(player);
        if (player.isSpectator() || (!managed && (!overworld || !progress.customTerritory() && !reachRestricted))) {
            lastInside.remove(id);
            return;
        }
        if (permitsDestination(player, level, player.getX(), player.getZ())) {
            if (managed && progress.dimension(idKey) == null) {
                if (!enterDimension(player)) {
                    evacuate(player);
                }
                return;
            }
            lastInside.put(id, new SafePosition(level, player.position()));
            return;
        }
        SafePosition saved = lastInside.get(id);
        Vec3 target = saved != null && saved.level() == level ? saved.position() : null;
        if (target == null || !permitsDestination(player, level, target.x, target.z)
            || !level.noCollision(player, player.getBoundingBox().move(target.subtract(player.position())))) {
            BlockPos spawn = reachRestricted ? reachHome(progress, player) : spawnOverride(level);
            if (spawn == null) {
                if (managed) {
                    evacuate(player);
                } else if (reachRestricted && player.connection != null) {
                    player.connection.disconnect(Component.translatableWithFallback("frontierunbound.reach.no_safe_home",
                        "There is no safe landing inside your Frontier reach. Contact the world owner."));
                }
                return;
            }
            target = Vec3.atBottomCenterOf(spawn);
        }
        player.stopRiding();
        player.teleportTo(level, target.x, target.y, target.z, Set.of(), player.getYRot(), player.getXRot(), false);
    }

    public static boolean permitsDestination(ServerLevel level, double x, double z) {
        var frontier = get(level.getServer());
        if (frontier == null || frontier.progress == null) {
            return true;
        }
        return level == frontier.server.overworld() ? frontier.progress.contains(x, z)
            : FrontierDimensionTravel.inside(frontier.progress, level, x, z);
    }

    public static boolean permitsInteraction(ServerLevel level, BlockPos pos) {
        return permitsDestination(level, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    public static boolean permitsInteraction(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return permitsDestination(player, level, pos.getX() + .5, pos.getZ() + .5);
    }

    public static boolean permitsDestination(ServerPlayer player, ServerLevel level, double x, double z) {
        if (!permitsDestination(level, x, z)) {
            return false;
        }
        var frontier = get(level.getServer());
        return frontier == null || frontier.server.overworld() != level || permitsReach(frontier.progress, player, x, z);
    }

    public boolean teamsEnabled() {
        return progress != null && progress.teams().enabled();
    }

    boolean teamRosterActive() {
        return teamsEnabled() || progress != null && progress.competitive().format() == CompetitiveProgress.Format.TEAMS;
    }

    public boolean restrictedReach() {
        return progress != null && progress.restrictedReach();
    }

    private static boolean permitsReach(WorldProgress state, ServerPlayer player, double x, double z) {
        if (state == null || !state.restrictedReach() || !eligible(player)) {
            return true;
        }
        return TerritoryBounds.start(state.origin(), state.playerReach(player.getUUID())).contains(x, z);
    }

    public ReachBoundary reachBoundary(ServerPlayer player) {
        if (!restrictedReach() || player.level() != server.overworld() || !eligible(player)) {
            return null;
        }
        int reach = progress.playerReach(player.getUUID());
        return reachBoundaries.computeIfAbsent(reach, size -> new ReachBoundary(TerritoryBounds.start(progress.origin(), size)));
    }

    private BlockPos reachHome(WorldProgress state, ServerPlayer player) {
        var level = server.overworld();
        var origin = state.origin();
        var column = new BlockPos(origin.x(), origin.y(), origin.z());
        if (safeStanding(level, column)) {
            return column;
        }
        var reach = TerritoryBounds.start(origin, player == null ? state.settings().startingWidth()
            : state.playerReach(player.getUUID()));
        for (BlockPos place : BlockPos.spiralAround(column, SPAWN_SEARCH_RADIUS, Direction.EAST, Direction.SOUTH)) {
            double x = place.getX() + .5;
            double z = place.getZ() + .5;
            if (reach.contains(x, z) && state.contains(x, z)) {
                var surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place);
                if (safeStanding(level, surface)) {
                    return surface;
                }
            }
        }
        return null;
    }

    void saveTeams(TeamLedger teams) throws IOException {
        saveMultiplayer(progress.withTeams(teams));
    }

    void saveIndividualMode(boolean enabled) throws IOException {
        saveMultiplayer(progress.withIndividualMode(enabled));
    }

    void saveCompetition(CompetitiveProgress.Format format) throws IOException {
        saveMultiplayer(progress.withCompetition(format));
    }

    void saveHybridMode(boolean enabled) throws IOException {
        saveMultiplayer(progress.withHybridMode(enabled));
    }

    void claimHybridReward(ServerPlayer player, Reward reward) throws IOException {
        if (!eligible(player)) {
            throw new IllegalStateException("Switch to Survival or Adventure to claim a Hybrid reward.");
        }
        storeProgress(progress.withHybridReward(player.getUUID(), reward));
        syncDashboard(player, ProgressOverview.from(progress));
        player.sendOverlayMessage(FrontierNotice.message(
            Component.translatableWithFallback("frontierunbound.hybrid.claimed_notice", "Hybrid reward claimed"),
            Component.translatableWithFallback("frontierunbound.hybrid." + reward.id() + ".name", reward.id())));
    }

    void claimPrestige(ServerPlayer player, Rank requested) throws IOException {
        if (!eligible(player) || !player.isAlive()) {
            throw new IllegalStateException("Claim Prestige in Survival or Adventure.");
        }
        var rank = requested == null ? progress.prestige(player.getUUID()).rank() : requested;
        storeProgress(progress.withPrestigeClaim(player.getUUID(), rank));
        syncPrestigeAdvancements(player);
        syncDashboard(player, ProgressOverview.from(progress));
        player.sendOverlayMessage(FrontierNotice.message(
            Component.translatableWithFallback("frontierunbound.prestige.claimed_notice", "Prestige rank earned"),
            Component.translatableWithFallback("frontierunbound.prestige." + rank.id(), rank.displayName())));
    }

    private void saveMultiplayer(WorldProgress next) throws IOException {
        var online = server.getPlayerList().getPlayers();
        if (next.restrictedReach()) {
            if (reachHome(next, null) == null) {
                throw new IllegalStateException("Keep a safe standing spot at the Frontier origin before changing progression mode or team membership.");
            }
            for (var player : online) {
                if (player.level() == server.overworld() && !permitsReach(next, player, player.getX(), player.getZ())
                    && reachHome(next, player) == null) {
                    throw new IllegalStateException("There is no safe landing for " + player.getScoreboardName() + ".");
                }
                next.competitive().recordPlayer(player.getUUID(), player.getScoreboardName(), eligible(player));
            }
        }
        storeProgress(next);
        lastReach.clear();
        var overview = ProgressOverview.from(progress);
        for (var player : online) {
            boolean synced = syncDashboard(player, overview);
            if (restrictedReach()) {
                if (!synced) {
                    player.connection.disconnect(Component.translatableWithFallback("frontierunbound.territory.client_required",
                        "Install a compatible Frontier Unbound client to join this world."));
                    continue;
                }
                lastReach.put(player.getUUID(), progress.playerReach(player.getUUID()));
                keepInside(player);
            }
        }
    }

    private void noticeReach(ServerPlayer player) {
        int reach = progress.playerReach(player.getUUID());
        Integer prior = lastReach.put(player.getUUID(), reach);
        if (prior == null || reach <= prior) {
            return;
        }
        if (progress.competitive().enabled()) {
            player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.competitive.expanded"),
                Component.translatable("frontierunbound.competitive.reach", reach, reach)));
        } else if (progress.individual().enabled()) {
            player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.individual.expanded"),
                Component.translatable("frontierunbound.individual.reach_blocks", reach, reach)));
        } else {
            player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.team.expanded",
                progress.teams().membership(player.getUUID())), Component.translatable("frontierunbound.team.reach", reach, reach)));
        }
    }

    public static boolean permitsTeleport(Entity entity, TeleportTransition transition) {
        if (entity instanceof FrontierGuardian || FrontierSiege.isMob(entity)) {
            return false;
        }
        Vec3 position = transition.position();
        double x = position.x + (transition.relatives().contains(Relative.X) ? entity.getX() : 0);
        double z = position.z + (transition.relatives().contains(Relative.Z) ? entity.getZ() : 0);
        ServerLevel target = transition.newLevel();
        if (entity instanceof ServerPlayer player ? !permitsDestination(player, target, x, z) : !permitsDestination(target, x, z)) {
            return false;
        }
        var frontier = get(target.getServer());
        if (!(entity instanceof ServerPlayer player) || player.level() == target || frontier == null
            || !FrontierDimensionTravel.active(frontier.progress)
            || (target != frontier.server.overworld()
                && frontier.progress.settings().dimensions().rule(FrontierDimensionTravel.id(target)) == null)) {
            return true;
        }
        Vec3 arrival = FrontierDimensionTravel.destination(player, transition);
        return frontier.travel.permitsArrival(frontier.progress, target, arrival)
            && FrontierDimensionTravel.safe(target, arrival, player);
    }

    public static boolean checkPortalEntry(ServerPlayer player, ServerLevel target) {
        var frontier = get(player.level().getServer());
        return target == null || player.isSpectator() || frontier == null
            || !FrontierDimensionTravel.active(frontier.progress) || frontier.travel.checkEntry(frontier.progress, player, target);
    }

    public static TeleportTransition validatePortal(ServerPlayer player, ServerLevel target, TeleportTransition transition) {
        var frontier = get(player.level().getServer());
        var valid = player.isSpectator() || frontier == null || !FrontierDimensionTravel.active(frontier.progress) ? transition
            : frontier.travel.validatePortal(frontier.progress, player, target, transition);
        if (frontier != null && valid != null && player.level() != valid.newLevel() && valid.newLevel() == frontier.server.overworld()
            && frontier.restrictedReach() && eligible(player)) {
            var destination = FrontierDimensionTravel.destination(player, valid);
            if (!permitsDestination(player, valid.newLevel(), destination.x, destination.z)) {
                var home = frontier.reachHome(frontier.progress, player);
                return home == null ? null : new TeleportTransition(valid.newLevel(), Vec3.atBottomCenterOf(home), Vec3.ZERO,
                    player.getYRot(), player.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET);
            }
        }
        return valid;
    }

    public static boolean restrictPortalFootprint(ServerLevel level) {
        var frontier = get(level.getServer());
        return FrontierBorder.chunks(level.getWorldBorder()) != null
            || (frontier != null && FrontierDimensionTravel.active(frontier.progress)
                && (level == frontier.server.overworld() || frontier.progress.dimension(FrontierDimensionTravel.id(level)) != null));
    }

    public static void arrived(ServerPlayer player) {
        var frontier = get(player.level().getServer());
        if (!player.isSpectator() && frontier != null && FrontierDimensionTravel.active(frontier.progress)
            && frontier.enterDimension(player)) {
            frontier.grantDimensionVisit(player);
        }
    }

    private void grantDimensionVisit(ServerPlayer player) {
        String dimension = FrontierDimensionTravel.id(player.level());
        var goal = switch (dimension) {
            case DimensionRules.NETHER -> SurvivalGoal.EMBER_CROSSING;
            case DimensionRules.END -> SurvivalGoal.THE_FAR_SHORE;
            default -> null;
        };
        if (goal != null && eligible(player) && progress.dimension(dimension) != null
            && inTerritory(player.level(), player.blockPosition())) {
            grantAdvancement(player, goal.path(), "visit");
        }
    }

    private boolean enterDimension(ServerPlayer player) {
        ServerLevel level = player.level();
        String id = FrontierDimensionTravel.id(level);
        if (progress.settings().dimensions().rule(id) == null || progress.dimension(id) != null) {
            return true;
        }
        if (!travel.permitsArrival(progress, level, player.position()) || !FrontierDimensionTravel.safe(level, player.position(), player)) {
            return false;
        }
        int dimensionGoals = WorldAdvancements.dimensionGoalCount(progress);
        BlockPos pos = player.blockPosition();
        if (!progress.enterDimension(id, new WorldProgress.Origin(pos.getX(), pos.getY(), pos.getZ()))) {
            return false;
        }
        dirty = true;
        travel.applyBorder(progress, level);
        if (eligible(player)) {
            awardOnce(player, "dimension/" + id, progress.settings().reward(Activity.DIMENSION, id, id, tag -> false));
        }
        flush();
        if (WorldAdvancements.dimensionGoalCount(progress) > dimensionGoals) {
            syncWorldAdvancements();
        }
        syncDashboard(player, ProgressOverview.from(progress));
        return true;
    }

    private boolean evacuate(ServerPlayer player) {
        var route = travel.returnRoute(progress, player);
        if (restrictedReach() && eligible(player)) {
            var destination = route == null ? null : FrontierDimensionTravel.destination(player, route);
            if (destination == null || !permitsDestination(player, server.overworld(), destination.x, destination.z)) {
                var home = reachHome(progress, player);
                route = home == null ? null : new TeleportTransition(server.overworld(), Vec3.atBottomCenterOf(home),
                    Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING);
            }
        }
        if (route == null) {
            return false;
        }
        player.stopRiding();
        return player.teleport(route) != null;
    }

    public boolean returnToOverworld(ServerPlayer player) {
        if (!FrontierDimensionTravel.active(progress) || player.level() == server.overworld()) {
            throw new IllegalStateException("Frontier return is available from other dimensions when dimension progression is enabled.");
        }
        String source = FrontierDimensionTravel.id(player.level());
        if (!evacuate(player)) {
            player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.dimensions.notice.unsafe"),
                Component.translatable("frontierunbound.dimensions.unsafe_detail")));
            return false;
        }
        player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.dimensions.notice.fallback"),
            Component.translatable("frontierunbound.dimensions.return_detail")));
        if (eligible(player) && progress.dimension(source) != null) {
            switch (source) {
                case DimensionRules.NETHER -> grantAdvancement(player, SurvivalGoal.SAFE_PASSAGE.path(), "nether");
                case DimensionRules.END -> grantAdvancement(player, SurvivalGoal.SAFE_PASSAGE.path(), "end");
                default -> { }
            }
        }
        return true;
    }

    private boolean syncDashboard(ServerPlayer player, ProgressOverview overview) {
        UUID id = player.getUUID();
        var payload = dashboardPayload(player, overview);
        if (payload.equals(lastDashboard.get(id))) {
            return true;
        }
        if (!FrontierDashboardNetwork.send(player, payload)) {
            return false;
        }
        lastDashboard.put(id, payload);
        return true;
    }

    public void openNexus(ServerPlayer player, BlockPos position, NexusTier tier) {
        var overview = progress == null ? null : ProgressOverview.from(progress);
        if (FrontierDashboardNetwork.send(player, dashboardPayload(player, overview).openingNexus(tier))) {
            lastNexus.put(player.getUUID(), new NexusAccess(player.level(), position.immutable()));
            if (progress != null && eligible(player) && player.level() == server.overworld() && inTerritory(player.level(), position)) {
                grantAdvancement(player, SurvivalGoal.NEXUS_NETWORK.path(), tier.id());
                var haste = player.getEffect(MobEffects.HASTE);
                if (tier == NexusTier.ANCIENT && haste != null && haste.getAmplifier() >= 1) {
                    grantAdvancement(player, SurvivalGoal.HASTENED_ACCESS.path(), "ancient_with_haste");
                }
            }
        }
    }

    private FrontierDashboardPayload dashboardPayload(ServerPlayer player, ProgressOverview overview) {
        if (overview == null) {
            return FrontierDashboardPayload.INACTIVE;
        }
        var upgrades = progress.settings().upgrades().stream().map(definition ->
            new FrontierDashboardPayload.UpgradeOption(definition, extensions.available(definition)
                ? progress.upgradeStatus(definition) : UpgradeDefinition.Status.ADDON_UNAVAILABLE,
                definition.effect() == UpgradeDefinition.Effect.CHUNK_DISCOUNT ? progress.projectedChunkCost(definition) : 0))
            .toList();
        return new FrontierDashboardPayload(overview, progress.contribution(player.getUUID()), travel.overview(progress),
            upgrades, null, progress.settings().furnaceRewards().dailyCap(),
            progress.furnaceRemaining(server.overworld().getGameTime()), progress.challenges(), progress.customChallenges(),
            progress.teams().view(player.getUUID(), progress.settings()),
            progress.individual().view(player.getUUID(), progress.settings()),
            progress.competitive().view(player.getUUID(), progress), progress.hybrid().view(player.getUUID()),
            progress.prestige(player.getUUID()));
    }

    private void observe(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos position = player.blockPosition();
        if (!inTerritory(level, position)
            || level == server.overworld() && !permitsReach(progress, player, player.getX(), player.getZ())) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        var biome = level.getBiome(position);
        if (level == server.overworld()) {
            SurvivalAdvancements.explored(player, position, progress.origin(), biome);
            if (player.isAlive() && player.getVehicle() instanceof AbstractMinecart cart && cart.isOnRails()
                && cart.getDeltaMovement().horizontalDistanceSqr() > 0.0001
                && progress.recordChallengeChunk(WorldChallenge.RAIL_EXCURSIONS, ChunkCell.at(cart.getX(), cart.getZ()))) {
                challengeRecorded(WorldChallenge.RAIL_EXCURSIONS);
            }
        } else {
            var visited = progress.dimension(dimension);
            if (level.dimension() == Level.NETHER && player.isAlive()
                && player.getVehicle() instanceof Strider strider
                && (strider.isInLava() || level.getFluidState(strider.getOnPos()).is(FluidTags.LAVA))
                && player.getKnownMovement().horizontalDistanceSqr() > 0.0001
                && progress.recordChallengeChunk(WorldChallenge.LAVA_CROSSINGS, ChunkCell.at(strider.getX(), strider.getZ()))) {
                challengeRecorded(WorldChallenge.LAVA_CROSSINGS);
            }
            if (level.dimension() == Level.END && player.isFallFlying()
                && level.getHeight(Heightmap.Types.WORLD_SURFACE, position.getX(), position.getZ()) == level.getMinY()) {
                if (visited != null) {
                    grantAdvancement(player, SurvivalGoal.VOID_GLIDE.path(), "over_void");
                }
                if (progress.recordChallengeChunk(WorldChallenge.VOID_SURVEY, ChunkCell.at(position.getX(), position.getZ()))) {
                    challengeRecorded(WorldChallenge.VOID_SURVEY);
                }
            }
            if (visited != null) {
                SurvivalAdvancements.exploredDimension(player, position, visited.origin(), dimension, biome);
            }
        }
        biome.unwrapKey().ifPresent(key -> {
            String id = key.identifier().toString();
            Observation observation = new Observation(dimension, id);
            Observation previous = lastObserved.put(player.getUUID(), observation);
            if (previous != null && !observation.equals(previous)
                && (progress.milestone() > 0 || progress.settings().dimensions().rule(dimension) != null)) {
                long dimensionXp = progress.settings().reward(Activity.DIMENSION, dimension, dimension, tag -> false);
                awardOnce(player, "dimension/" + dimension, dimensionXp);
                long biomeXp = progress.settings().reward(Activity.BIOME, id, dimension,
                    tag -> biome.is(TagKey.create(Registries.BIOME, Identifier.parse(tag))));
                long credited = awardOnce(player, "biome/" + dimension + "/" + id,
                    upgradedReward(level, Activity.BIOME, biomeXp));
                if (level == server.overworld() && credited > biomeXp) {
                    grantAdvancement(player, SurvivalGoal.SURVEY_DIVIDEND.path(), "boosted_discovery");
                }
            }
            if (level == server.overworld() && progress.recordChallengeBiome(id)) {
                challengeRecorded(WorldChallenge.BIOMES);
            }
        });
    }

    public void placed(ServerLevel level, BlockPos pos, BlockState state) {
        if (progress == null) {
            return;
        }
        datapackBlockRewards.refresh(server.getResourceManager());
        boolean tracked = (level == server.overworld() && (state.is(CHALLENGE_ORES) || state.is(Blocks.CLAY)
            || tracksChallengePlacement(state)))
            || (level.dimension() == Level.NETHER && (state.is(CHALLENGE_NETHER_ORES) || state.is(Blocks.GLOWSTONE)))
            || datapackBlockRewards.reward(state.getBlock()) != null
            || savedBlockReward(Activity.MINE, level, state) > 0;
        if (tracked && progress.trackPlacement(level.dimension().identifier().toString(), pos.asLong())) {
            dirty = true;
        }
    }

    private boolean tracksChallengePlacement(BlockState state) {
        if (progress.settings().customChallenges().isEmpty()) {
            return false;
        }
        String entry = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        for (var definition : progress.settings().customChallenges()) {
            if (definition.trigger() == Trigger.MINE_BLOCK && definition.entry().equals(entry)
                && progress.challengeCount(definition.id()) < definition.rule().target()) {
                return true;
            }
        }
        return false;
    }

    public void built(ServerPlayer player, BlockPos pos, BlockState state, Item item) {
        var level = player.level();
        if (progress == null || !eligible(player) || !inTerritory(level, pos)) {
            return;
        }
        if (level == server.overworld()) {
            SurvivalAdvancements.built(player, pos, state, item, progress.origin());
            if (progress.recordChallengeWorkstation(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) {
                challengeRecorded(WorldChallenge.WORKSHOPS);
            }
            if (state.getBlock() instanceof BaseRailBlock
                && progress.recordChallengeChunk(WorldChallenge.RAIL_CHUNKS, ChunkCell.at(pos.getX(), pos.getZ()))) {
                challengeRecorded(WorldChallenge.RAIL_CHUNKS);
            }
            if (state.is(Blocks.SPONGE) && level.getBlockState(pos).is(Blocks.WET_SPONGE)) {
                grantAdvancement(player, SurvivalGoal.DRY_DOCK.path(), "absorbed_water");
                if (progress.recordChallengeChunk(WorldChallenge.DRY_DOCKS, ChunkCell.at(pos.getX(), pos.getZ()))) {
                    challengeRecorded(WorldChallenge.DRY_DOCKS);
                }
            }
            if ((state.is(Blocks.HAY_BLOCK) && CampfireBlock.isLitCampfire(level.getBlockState(pos.above())))
                || (CampfireBlock.isLitCampfire(state) && level.getBlockState(pos.below()).is(Blocks.HAY_BLOCK))) {
                grantAdvancement(player, SurvivalGoal.SMOKE_SIGNAL.path(), "hay_campfire");
                if (progress.recordChallengeChunk(WorldChallenge.SIGNAL_FIRES, ChunkCell.at(pos.getX(), pos.getZ()))) {
                    challengeRecorded(WorldChallenge.SIGNAL_FIRES);
                }
            }
            if (SurvivalAdvancements.completesBridge(level, pos, state)) {
                grantAdvancement(player, SurvivalGoal.BRIDGEWRIGHT.path(), "span");
                if (progress.recordChallengeChunk(WorldChallenge.BRIDGES, ChunkCell.at(pos.getX(), pos.getZ()))) {
                    challengeRecorded(WorldChallenge.BRIDGES);
                }
            }
        } else if (level.dimension() == Level.END) {
            if (progress.dimension(DimensionRules.END) != null) {
                SurvivalAdvancements.builtEnd(player, pos, state);
            }
            if (state.is(Blocks.END_ROD)
                && progress.recordChallengeChunk(WorldChallenge.END_LIGHTS, ChunkCell.at(pos.getX(), pos.getZ()))) {
                challengeRecorded(WorldChallenge.END_LIGHTS);
            }
        }
    }

    public void movePlacement(ServerLevel level, BlockPos source, BlockPos destination) {
        if (progress == null) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        boolean placed = progress.removePlacement(dimension, source.asLong());
        dirty |= progress.removePlacement(dimension, destination.asLong());
        if (placed) {
            dirty |= progress.trackPlacement(dimension, destination.asLong());
        }
    }

    public void furnaceCompleted(ServerLevel level, BlockPos pos, String recipe) {
        if (progress != null && level == server.overworld() && inTerritory(level, pos)) {
            boolean hadReward = progress.hasEarnedFurnaceReward();
            boolean hadCompletedShift = progress.hasCompletedFoundryShift();
            if (awardWorld(() -> progress.awardFurnace(recipe, level.getGameTime())) > 0
                && (!hadReward || (!hadCompletedShift && progress.hasCompletedFoundryShift()))) {
                syncWorldAdvancements();
            }
            if (RAW_IRON_SMELTING.equals(recipe)) {
                recordChallenge(WorldChallenge.IRONWORKS);
            }
        }
    }

    public void lodestoneBound(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        if (progress == null || !eligible(player) || !inTerritory(level, pos)) {
            return;
        }
        if (level == server.overworld()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var neighbor = pos.relative(side);
                if (inTerritory(level, neighbor) && level.getBlockState(neighbor).getBlock() instanceof NexusBlock) {
                    grantAdvancement(player, SurvivalGoal.NEXUS_BEARING.path(), "nexus_compass");
                    break;
                }
            }
            long dx = (long) pos.getX() - progress.origin().x();
            long dz = (long) pos.getZ() - progress.origin().z();
            if (dx * dx + dz * dz >= WAYSTONE_DISTANCE * WAYSTONE_DISTANCE
                && progress.recordChallengeChunk(WorldChallenge.WAYSTONES, ChunkCell.at(pos.getX(), pos.getZ()))) {
                challengeRecorded(WorldChallenge.WAYSTONES);
            }
            return;
        }
        String dimension = FrontierDimensionTravel.id(level);
        if (progress.dimension(dimension) != null) {
            switch (dimension) {
                case DimensionRules.NETHER -> grantAdvancement(player, SurvivalGoal.A_FIXED_POINT.path(), "nether");
                case DimensionRules.END -> grantAdvancement(player, SurvivalGoal.A_FIXED_POINT.path(), "end");
                default -> { }
            }
        }
    }

    public void offeredGold(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        if (progress != null && level.dimension() == Level.NETHER && eligible(player) && inTerritory(level, pos)) {
            if (progress.dimension(DimensionRules.NETHER) != null) {
                grantAdvancement(player, SurvivalGoal.GOLDEN_OFFERING.path(), "accepted_gold");
            }
            recordChallenge(WorldChallenge.PIGLIN_OFFERS);
        }
    }

    public void bottledBreath(ServerPlayer player) {
        var level = player.level();
        if (progress != null && level.dimension() == Level.END && eligible(player) && inTerritory(level, player.blockPosition())) {
            if (progress.dimension(DimensionRules.END) != null) {
                grantAdvancement(player, SurvivalGoal.DRAGONS_DRAUGHT.path(), "bottled_breath");
            }
            recordChallenge(WorldChallenge.BREATH);
        }
    }

    public void craftedEndCache(ServerPlayer player) {
        var level = player.level();
        if (progress != null && level.dimension() == Level.END && eligible(player) && inTerritory(level, player.blockPosition())) {
            if (progress.dimension(DimensionRules.END) != null) {
                grantAdvancement(player, SurvivalGoal.END_CACHE.path(), "shulker_box");
            }
            recordChallenge(WorldChallenge.END_CARGO);
        }
    }

    public void brushed(ServerPlayer player, BlockPos pos, BlockState state) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && inTerritory(level, pos)) {
            SurvivalAdvancements.brushed(player, state);
            if (state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.SUSPICIOUS_GRAVEL)) {
                recordChallenge(WorldChallenge.RELICS);
            }
        }
    }

    public void pearlTraversed(ServerPlayer player, Vec3 start) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player)
            && permitsDestination(level, start.x, start.z) && inTerritory(level, player.blockPosition())) {
            double dx = player.getX() - start.x;
            double dz = player.getZ() - start.z;
            if (dx * dx + dz * dz >= 24 * 24) {
                grantAdvancement(player, SurvivalGoal.PEARL_TRAVERSE.path(), "pearl_distance");
                recordChallenge(WorldChallenge.PEARL_TRAVEL);
            }
        }
    }

    public void chorusTeleported(ServerPlayer player, Vec3 start) {
        var level = player.level();
        if (progress != null && level.dimension() == Level.END && eligible(player)
            && permitsDestination(level, start.x, start.z) && inTerritory(level, player.blockPosition())) {
            recordChallenge(WorldChallenge.CHORUS);
        }
    }

    public record MiningSnapshot(BlockState state, boolean correctTool, boolean silkTouch, int fortune, boolean attachedGourd,
                                 boolean pickaxe, boolean shovel, boolean occupiedHive, boolean lastDurability) {}

    public record BlockUseSnapshot(BlockState state, Item item, boolean hoe, BlockPos unlitLamp) {}

    public void used(ServerPlayer player, BlockPos pos, BlockUseSnapshot snapshot, BlockState result) {
        var level = player.level();
        if (progress == null || !eligible(player) || !inTerritory(level, pos)) {
            return;
        }
        if (level == server.overworld()) {
            boolean calmHoneyHarvest = SurvivalAdvancements.calmHoneyHarvest(level, pos, snapshot.state(), result);
            SurvivalAdvancements.used(player, pos, snapshot, result, calmHoneyHarvest);
            if (calmHoneyHarvest && snapshot.item() == Items.GLASS_BOTTLE) {
                recordChallenge(WorldChallenge.HONEY);
            }
            var before = snapshot.state();
            if (snapshot.item() == Items.HONEYCOMB && before.is(Blocks.COPPER_BLOCK.weathering().oxidized())
                && result.is(Blocks.COPPER_BLOCK.waxed().oxidized())) {
                grantAdvancement(player, SurvivalGoal.COPPER_CARE.path(), "waxed_copper");
                if (progress.recordChallengeChunk(WorldChallenge.COPPER_SEAL, ChunkCell.at(pos.getX(), pos.getZ()))) {
                    challengeRecorded(WorldChallenge.COPPER_SEAL);
                }
            }
            if (before.is(Blocks.SWEET_BERRY_BUSH) && result.is(Blocks.SWEET_BERRY_BUSH)
                && before.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE
                && result.getValue(SweetBerryBushBlock.AGE) == 1) {
                grantAdvancement(player, SurvivalGoal.BERRY_FORAGER.path(), "sweet_berries");
                recordChallenge(WorldChallenge.BERRIES);
            } else if (CaveVines.hasGlowBerries(before) && result.is(before.getBlock()) && !CaveVines.hasGlowBerries(result)) {
                grantAdvancement(player, SurvivalGoal.BERRY_FORAGER.path(), "glow_berries");
                recordChallenge(WorldChallenge.BERRIES);
            }
            if (before.is(Blocks.COMPOSTER) && before.getValue(ComposterBlock.LEVEL) == ComposterBlock.READY
                && result.is(Blocks.COMPOSTER) && result.getValue(ComposterBlock.LEVEL) == ComposterBlock.MIN_LEVEL) {
                grantAdvancement(player, SurvivalGoal.COMPOST_CYCLE.path(), "bone_meal");
                recordChallenge(WorldChallenge.COMPOST);
            }
            var lamp = snapshot.unlitLamp();
            if (lamp != null && result.is(Blocks.LEVER) && result.getValue(BlockStateProperties.POWERED) && inTerritory(level, lamp)) {
                var lampState = level.getBlockState(lamp);
                if (lampState.is(Blocks.REDSTONE_LAMP) && lampState.getValue(BlockStateProperties.LIT)) {
                    grantAdvancement(player, SurvivalGoal.LIGHT_ON_DEMAND.path(), "switched_on");
                    if (progress.recordChallengeChunk(WorldChallenge.LAMPS, ChunkCell.at(lamp.getX(), lamp.getZ()))) {
                        challengeRecorded(WorldChallenge.LAMPS);
                    }
                }
            }
        } else if (level.dimension() == Level.NETHER) {
            usedInNether(player, pos, snapshot, result);
        }
    }

    private void usedInNether(ServerPlayer player, BlockPos pos, BlockUseSnapshot snapshot, BlockState result) {
        boolean managed = progress.dimension(DimensionRules.NETHER) != null;
        var before = snapshot.state();
        if (snapshot.item() == Items.BONE_MEAL) {
            String canopy = before.is(Blocks.CRIMSON_FUNGUS) && result.is(Blocks.CRIMSON_STEM) ? "crimson"
                : before.is(Blocks.WARPED_FUNGUS) && result.is(Blocks.WARPED_STEM) ? "warped" : null;
            if (canopy != null) {
                if (managed) {
                    grantAdvancement(player, SurvivalGoal.NETHER_CANOPY.path(), canopy);
                }
                recordChallenge(WorldChallenge.FUNGI);
            }
        }
        if (snapshot.item() == Items.GLOWSTONE && before.is(Blocks.RESPAWN_ANCHOR) && result.is(Blocks.RESPAWN_ANCHOR)
            && before.getValue(RespawnAnchorBlock.CHARGE) < RespawnAnchorBlock.MAX_CHARGES
            && result.getValue(RespawnAnchorBlock.CHARGE) == RespawnAnchorBlock.MAX_CHARGES) {
            if (managed) {
                grantAdvancement(player, SurvivalGoal.ANCHOR_POINT.path(), "fully_charged");
            }
            if (progress.recordChallengeChunk(WorldChallenge.ANCHORS, ChunkCell.at(pos.getX(), pos.getZ()))) {
                challengeRecorded(WorldChallenge.ANCHORS);
            }
        }
    }

    public void mined(ServerPlayer player, BlockPos pos, MiningSnapshot snapshot) {
        if (progress == null) {
            return;
        }
        BlockState oldState = snapshot.state();
        ServerLevel level = player.level();
        boolean placed = progress.removePlacement(level.dimension().identifier().toString(), pos.asLong());
        dirty |= placed;
        if (!eligible(player) || !inTerritory(level, pos)) {
            return;
        }
        if (level == server.overworld()) {
            if (snapshot.correctTool() && oldState.getBlock() instanceof NexusBlock nexus) {
                SurvivalAdvancements.minedNexus(player, nexus);
            }
            SurvivalAdvancements.minedCrystal(player, pos, snapshot);
            SurvivalAdvancements.minedObsidian(player, snapshot);
            SurvivalAdvancements.minedShrieker(player, snapshot);
            SurvivalAdvancements.minedClay(player, snapshot);
            SurvivalAdvancements.collectedMaterials(player, snapshot);
            SurvivalAdvancements.harvestedProduce(player, pos, snapshot);
        } else if (level.dimension().equals(Level.NETHER) && progress.dimension(DimensionRules.NETHER) != null
            && oldState.is(Blocks.GLOWSTONE) && snapshot.correctTool() && snapshot.silkTouch()) {
            grantAdvancement(player, SurvivalGoal.LIGHT_FROM_BELOW.path(), "silk_glowstone");
        }
        boolean harvested = oldState.getBlock() instanceof CropBlock crop && crop.isMaxAge(oldState);
        Activity activity = harvested ? Activity.HARVEST : Activity.MINE;
        long reward = harvested || (!placed && snapshot.correctTool()) ? blockReward(activity, level, oldState) : 0;
        var origin = progress.origin();
        if (!placed && level == server.overworld() && progress.width() == 1 && progress.depth() == 1
            && pos.getX() == origin.x() && pos.getZ() == origin.z() && pos.getY() == origin.y() - 1) {
            var map = progress.chunkMap();
            long firstExpansion = map == null ? progress.settings().requirement(progress.settings().milestones().get(1))
                : map.cost();
            long current = map == null ? progress.earnedXp() : progress.spendableXp();
            awardOnce(player, "origin/survey", Math.max(0, firstExpansion - current));
        } else {
            long beforeUpgrade = reward;
            reward = upgradedReward(level, activity, reward);
            boolean directBonus = reward > beforeUpgrade;
            boolean fortuneBonus = false;
            if (reward > 0 && activity == Activity.MINE && level == server.overworld()
                && oldState.is(FORTUNE_ORES)) {
                long boosted = progress.fortuneReward(reward, () -> level.getRandom().nextInt(100));
                fortuneBonus = boosted > reward;
                reward = boosted;
            }
            award(player, reward);
            if (directBonus) {
                grantAdvancement(player, SurvivalGoal.THREE_TRADES.path(), harvested ? "harvest" : "mining");
            }
            if (fortuneBonus) {
                grantAdvancement(player, SurvivalGoal.FORTUNE_IN_ACTION.path(), "fortune_bonus");
            }
            if (reward > 0 && level == server.overworld()) {
                if (harvested) {
                    SurvivalAdvancements.harvested(player, pos, oldState);
                } else {
                    SurvivalAdvancements.mined(player, pos, snapshot);
                }
            } else if (reward > 0 && !harvested && level.dimension().equals(Level.NETHER)
                && progress.dimension(DimensionRules.NETHER) != null) {
                SurvivalAdvancements.minedNether(player, oldState);
            }
        }
        if (level == server.overworld()) {
            if (!progress.settings().customChallenges().isEmpty() && !harvested && !placed && snapshot.correctTool()
                && permitsInteraction(player, level, pos)
                && permitsReach(progress, player, player.getX(), player.getZ())) {
                recordCustomChallenges(Trigger.MINE_BLOCK, BuiltInRegistries.BLOCK.getKey(oldState.getBlock()).toString());
            }
            if (harvested) {
                recordChallenge(WorldChallenge.CROPS);
            } else if (oldState.is(Blocks.COCOA) && oldState.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE) {
                recordChallenge(WorldChallenge.COCOA);
            } else if (snapshot.attachedGourd()) {
                recordChallenge(WorldChallenge.GOURD_BASKETS);
            } else if (!placed && snapshot.correctTool() && oldState.is(CHALLENGE_ORES)) {
                recordChallenge(WorldChallenge.ORES);
            } else if (!placed && snapshot.correctTool() && snapshot.shovel() && oldState.is(Blocks.CLAY)) {
                recordChallenge(WorldChallenge.CLAY);
            }
        } else if (level.dimension() == Level.NETHER) {
            if (!placed && snapshot.correctTool() && oldState.is(CHALLENGE_NETHER_ORES)) {
                recordChallenge(WorldChallenge.NETHER_ORES);
            } else if (!placed && snapshot.correctTool() && snapshot.silkTouch() && oldState.is(Blocks.GLOWSTONE)) {
                recordChallenge(WorldChallenge.GLOWSTONE);
            } else if (oldState.is(Blocks.NETHER_WART) && oldState.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
                recordChallenge(WorldChallenge.NETHER_WART);
            }
        }
    }

    public void bred(ServerPlayer player, Animal first, Animal second, AgeableMob child) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && child != null
            && first.getType() == child.getType() && second.getType() == child.getType()
            && first.level() == level && second.level() == level
            && inTerritory(level, first.blockPosition()) && inTerritory(level, second.blockPosition())) {
            SurvivalAdvancements.bred(player, child.getType());
            recordChallenge(WorldChallenge.BREEDING);
        }
    }

    private void recordChallenge(WorldChallenge challenge) {
        if (progress.recordChallenge(challenge)) {
            challengeRecorded(challenge);
        }
    }

    private void challengeRecorded(WorldChallenge challenge) {
        challengeRecorded(progress.challengeCount(challenge), challenge.rule(progress.settings()),
            Component.translatable("frontierunbound.challenge." + challenge.id() + ".title"));
    }

    private void recordCustomChallenges(Trigger trigger, String entry) {
        for (var definition : progress.settings().customChallenges()) {
            if (definition.trigger() == trigger && definition.entry().equals(entry)
                && progress.recordCustomChallenge(definition.id())) {
                challengeRecorded(progress.challengeCount(definition.id()), definition.rule(),
                    Component.translatableWithFallback("frontierunbound.challenge.custom_title", "%s", definition.name()));
            }
        }
    }

    private void challengeRecorded(int count, WorldChallenge.Rule rule, Component title) {
        dirty = true;
        if (count != rule.target()) {
            return;
        }
        long credited = rule.xp() > 0 ? awardWorld(() -> progress.award(null, rule.xp())) : 0;
        flush();
        var message = FrontierNotice.challengeCompleted(title, credited);
        server.getPlayerList().getPlayers().forEach(player -> player.sendOverlayMessage(message));
    }

    private long upgradedReward(ServerLevel level, Activity activity, long reward) {
        return level == server.overworld() ? progress.improvedReward(activity, reward) : reward;
    }

    public void sheared(ServerPlayer player, Sheep sheep) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player)
            && sheep.level() == level && sheep.isSheared() && inTerritory(level, sheep.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.SHEPHERDS_TALLY.path(), sheep.getColor() == DyeColor.WHITE ? "white" : "coloured");
            recordChallenge(WorldChallenge.WOOL);
        }
    }

    public void caughtFish(ServerPlayer player, FishingHook hook, Collection<ItemStack> loot) {
        var level = player.level();
        if (progress != null && level == server.overworld() && hook.level() == level && eligible(player)
            && inTerritory(level, player.blockPosition()) && inTerritory(level, hook.blockPosition())
            && loot.stream().anyMatch(stack -> stack.is(ItemTags.FISHES))) {
            recordChallenge(WorldChallenge.FISH);
        }
    }

    public void usedTotem(ServerPlayer player) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && inTerritory(level, player.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.TOTEMS_PROMISE.path(), "lethal_hit");
            recordChallenge(WorldChallenge.TOTEMS);
        }
    }

    public void milked(ServerPlayer player, AgeableMob animal) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && animal.level() == level
            && inTerritory(level, animal.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.MILK_RUN.path(), animal.getType() == EntityTypes.COW ? "cow" : "goat");
            recordChallenge(WorldChallenge.MILK);
        }
    }

    public void fedYoungAnimal(ServerPlayer player, AgeableMob animal) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && animal.level() == level
            && inTerritory(level, animal.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.NURSERY_ROUNDS.path(), animal.getType() == EntityTypes.COW ? "calf" : "chick");
            recordChallenge(WorldChallenge.YOUNG_STOCK);
        }
    }

    public void clearedPoisonWithMilk(ServerPlayer player) {
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && inTerritory(level, player.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.MILK_ANTIDOTE.path(), "poison_cured");
            recordChallenge(WorldChallenge.ANTIDOTE);
        }
    }

    public void finishedCritical(ServerPlayer player, Entity target) {
        if (target instanceof FrontierGuardian || FrontierSiege.isMob(target)) {
            return;
        }
        var level = player.level();
        if (progress != null && level == server.overworld() && eligible(player) && target.level() == level
            && target instanceof LivingEntity victim && target instanceof Enemy && victim.isDeadOrDying()
            && inTerritory(level, target.blockPosition())) {
            if (killReward(level, target.getType()) > 0) {
                grantAdvancement(player, SurvivalGoal.FALLING_STRIKE.path(), "critical_defeat");
            }
            recordChallenge(WorldChallenge.CRITICALS);
        }
    }

    public void brokeShield(ServerPlayer player, DamageSource source) {
        var level = player.level();
        var attacker = source.getDirectEntity();
        if (progress != null && level == server.overworld() && eligible(player) && attacker instanceof Enemy
            && attacker == source.getEntity() && source.is(DamageTypes.MOB_ATTACK) && attacker.level() == level
            && inTerritory(level, player.blockPosition()) && inTerritory(level, attacker.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.LAST_GUARD.path(), "shield_broken");
        }
    }

    public void blockedProjectile(ServerPlayer player, DamageSource source) {
        var level = player.level();
        var shooter = source.getEntity();
        if (progress == null || !eligible(player) || !inTerritory(level, player.blockPosition())
            || shooter == null || shooter.level() != level) {
            return;
        }
        if (level == server.overworld() && shooter.getType() == EntityTypes.SKELETON
            && source.getDirectEntity() instanceof AbstractArrow) {
            grantAdvancement(player, SurvivalGoal.ARROW_GUARD.path(), "skeleton_arrow");
            recordChallenge(WorldChallenge.SHIELD_LINE);
        } else if (level.dimension() == Level.END && shooter.getType() == EntityTypes.SHULKER
            && source.getDirectEntity() instanceof ShulkerBullet) {
            recordChallenge(WorldChallenge.SHELL_GUARD);
        }
    }

    public float protectedDamage(ServerPlayer player, ServerLevel level, DamageSource source, float damage) {
        if (progress != null && level == server.overworld() && eligible(player)
            && source.getEntity() instanceof Enemy && source.getEntity().level() == level
            && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && inTerritory(level, player.blockPosition())) {
            return progress.reduceHostileDamage(damage);
        }
        return damage;
    }

    public void survivedHit(ServerPlayer player, ServerLevel level, DamageSource source, float damage) {
        if (protectedDamage(player, level, source, damage) < damage) {
            grantAdvancement(player, SurvivalGoal.WARD_AT_WORK.path(), "mitigated_hit");
        }
        var explosive = source.getDirectEntity();
        if (progress != null && level == server.overworld() && eligible(player) && source.is(DamageTypeTags.IS_EXPLOSION)
            && explosive != null && explosive.getType() == EntityTypes.CREEPER && explosive.level() == level
            && inTerritory(level, player.blockPosition()) && inTerritory(level, explosive.blockPosition())) {
            grantAdvancement(player, SurvivalGoal.BLAST_SURVIVOR.path(), "creeper_blast");
        }
    }

    public float hybridDamage(ServerPlayer player, ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypes.FALL) && hybridRewardApplies(player, level, Reward.SURE_FOOTING)) {
            return Reward.SURE_FOOTING.apply(damage);
        }
        if (source.getEntity() instanceof Enemy && source.getEntity().level() == level
            && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            && hybridRewardApplies(player, level, Reward.FRONTIER_GRIT)) {
            return Reward.FRONTIER_GRIT.apply(damage);
        }
        return damage;
    }

    public float hybridExhaustion(ServerPlayer player, float exhaustion) {
        return hybridRewardApplies(player, player.level(), Reward.TRAIL_ENDURANCE)
            ? Reward.TRAIL_ENDURANCE.apply(exhaustion) : exhaustion;
    }

    private boolean hybridRewardApplies(ServerPlayer player, ServerLevel level, Reward reward) {
        return progress != null && level == server.overworld() && eligible(player)
            && progress.hybrid().activeReward(player.getUUID(), reward) && inTerritory(level, player.blockPosition());
    }

    private long blockReward(Activity activity, ServerLevel level, BlockState state) {
        if (activity == Activity.MINE) {
            datapackBlockRewards.refresh(server.getResourceManager());
            Long reward = datapackBlockRewards.reward(state.getBlock());
            if (reward != null) {
                return reward;
            }
        }
        return savedBlockReward(activity, level, state);
    }

    private long savedBlockReward(Activity activity, ServerLevel level, BlockState state) {
        return progress.settings().reward(activity, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
            level.dimension().identifier().toString(),
            tag -> state.is(TagKey.create(Registries.BLOCK, Identifier.parse(tag))));
    }

    String datapackBlockRewardStatus() {
        datapackBlockRewards.refresh(server.getResourceManager());
        return datapackBlockRewards.status();
    }

    public void killed(LivingEntity entity, DamageSource source) {
        if (progress == null) {
            return;
        }
        if (entity instanceof FrontierGuardian boss) {
            guardian.defeated(boss, source);
            return;
        }
        if (FrontierSiege.isMob(entity)) {
            siege.defeated(entity, source);
            return;
        }
        if (source.getEntity() instanceof Wolf wolf && source.getDirectEntity() == wolf && source.is(DamageTypes.MOB_ATTACK)) {
            if (wolf.isTame() && wolf.getOwner() instanceof ServerPlayer owner && eligible(owner)
                && entity instanceof Enemy && wolf.level() == server.overworld() && entity.level() == wolf.level()
                && owner.level() == wolf.level() && inTerritory(owner.level(), entity.blockPosition())
                && inTerritory(owner.level(), wolf.blockPosition())) {
                if (killReward(owner.level(), entity.getType()) > 0) {
                    grantAdvancement(owner, SurvivalGoal.PACK_DEFENDER.path(), "wolf_defeat");
                }
                recordChallenge(WorldChallenge.WOLF_PATROL);
            }
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer player) || !eligible(player)
            || !inTerritory(player.level(), entity.blockPosition())) {
            return;
        }
        var type = entity.getType();
        long xp = killReward(player.level(), type);
        boolean sameLevel = entity.level() == player.level();
        long upgraded = sameLevel ? upgradedReward(player.level(), Activity.KILL, xp) : xp;
        award(player, upgraded);
        if (!progress.settings().customChallenges().isEmpty() && sameLevel && entity.level() == server.overworld()
            && permitsInteraction(player, player.level(), entity.blockPosition())
            && permitsReach(progress, player, player.getX(), player.getZ())) {
            recordCustomChallenges(Trigger.KILL_ENTITY, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        }
        if (sameLevel && entity.level() == server.overworld() && entity instanceof Enemy) {
            recordChallenge(WorldChallenge.HOSTILES);
            if (type == EntityTypes.WITHER) {
                recordChallenge(WorldChallenge.WITHER);
            } else if (type == EntityTypes.SKELETON && source.is(DamageTypes.ARROW)
                && source.getDirectEntity() instanceof AbstractArrow) {
                recordChallenge(WorldChallenge.COUNTERSHOT_CREW);
            }
        } else if (sameLevel && entity.level().dimension() == Level.END && type == EntityTypes.SHULKER) {
            recordChallenge(WorldChallenge.END_SHULKERS);
        } else if (sameLevel && entity.level().dimension() == Level.NETHER && type == EntityTypes.PIGLIN_BRUTE) {
            recordChallenge(WorldChallenge.BASTION_BREAKERS);
        }
        if (upgraded > xp) {
            grantAdvancement(player, SurvivalGoal.THREE_TRADES.path(), "combat");
        }
        if (sameLevel && player.level().dimension() == Level.NETHER && type == EntityTypes.GHAST
            && source.getDirectEntity() instanceof LargeFireball && source.is(DamageTypes.FIREBALL)) {
            if (progress.dimension(DimensionRules.NETHER) != null) {
                grantAdvancement(player, SurvivalGoal.BORROWED_FIRE.path(), "returned_fireball");
            }
            recordChallenge(WorldChallenge.GHAST_RETURNS);
        }
        if (xp > 0 && entity instanceof Enemy && sameLevel) {
            if (entity.level() == server.overworld()) {
                SurvivalAdvancements.killed(player, entity, source);
            } else if (type == EntityTypes.SHULKER && player.level().dimension().equals(Level.END)
                && progress.dimension(DimensionRules.END) != null) {
                grantAdvancement(player, SurvivalGoal.SHELLBREAKER.path(), "shulker");
            }
        }
    }

    private long killReward(ServerLevel level, EntityType<?> type) {
        return progress.settings().reward(Activity.KILL, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(),
            level.dimension().identifier().toString(),
            tag -> type.builtInRegistryHolder().is(TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(tag))));
    }

    public void advancement(ServerPlayer player, AdvancementHolder advancement) {
        var display = advancement.value().display();
        if (progress == null || !eligible(player) || display.isEmpty()) {
            return;
        }
        String id = advancement.id().toString();
        if (SurvivalGoal.includes(id)) {
            player.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.notice.advancement_complete"),
                display.get().title()));
        }
        if (progress.settings().advancementRewards().containsKey(id)) {
            payAdvancementReward(new AdvancementClaim(player.getUUID(), id, display.get().title()));
        } else if (!advancement.id().getNamespace().equals(MOD_ID) && !progress.claimedWorldAdvancement(id)) {
            long xp = progress.settings().reward(Activity.ADVANCEMENT, id,
                player.level().dimension().identifier().toString(), tag -> false);
            awardOnce(player, WorldProgress.playerAdvancementClaim(player.getUUID(), id), xp);
        }
    }

    private void retryAdvancementRewards() {
        List.copyOf(pendingAdvancementRewards).forEach(this::payAdvancementReward);
    }

    private void payAdvancementReward(AdvancementClaim claim) {
        var updated = progress.advancementRewardCopy(claim.player(), claim.id());
        if (updated == null) {
            pendingAdvancementRewards.remove(claim);
            return;
        }
        try {
            ProgressFiles.writeWorld(save, updated);
        } catch (IOException e) {
            if (pendingAdvancementRewards.add(claim)) {
                LOG.error("Could not save FXP reward for advancement {}. The server will retry it.", claim.id(), e);
            }
            return;
        }
        pendingAdvancementRewards.remove(claim);
        long reward = updated.earnedXp() - progress.earnedXp();
        awardWorld(() -> {
            progress = updated;
            dirty = false;
            saveFailed = false;
            return reward;
        }, true);
        var player = server.getPlayerList().getPlayer(claim.player());
        if (player != null) {
            player.sendOverlayMessage(FrontierNotice.advancementReward(claim.title(), reward));
        }
    }

    private long awardOnce(ServerPlayer player, String key, long amount) {
        if (amount > 0 && progress.claim(key)) {
            dirty = true;
            return award(player, amount);
        }
        return 0;
    }

    private long award(ServerPlayer player, long amount) {
        if (amount <= 0) {
            return 0;
        }
        ServerLevel level = player.level();
        if (level == server.overworld() && !permitsReach(progress, player, player.getX(), player.getZ())) {
            return 0;
        }
        String dimension = FrontierDimensionTravel.id(level);
        var rule = progress.settings().dimensions().rule(dimension);
        if (rule == null || rule.mode() == DimensionRules.Mode.SHARED) {
            return rule == null || progress.canEnter(dimension) ? award(player.getUUID(), amount) : 0;
        }
        return enterDimension(player) ? awardDimension(level, amount, player) : 0;
    }

    public long awardDimension(ServerLevel level, long amount) {
        return awardDimension(level, amount, null);
    }

    private long awardDimension(ServerLevel level, long amount, ServerPlayer player) {
        String dimension = FrontierDimensionTravel.id(level);
        var rule = progress.settings().dimensions().rule(dimension);
        var before = progress.dimension(dimension);
        if (rule == null || before == null || rule.mode() == DimensionRules.Mode.SHARED) {
            throw new IllegalStateException("An independent or linked dimension must be visited before adding local FXP.");
        }
        boolean netherReward = player != null && eligible(player) && DimensionRules.NETHER.equals(dimension)
            && inTerritory(level, player.blockPosition());
        int dimensionGoals = WorldAdvancements.dimensionGoalCount(progress);
        long credited = progress.awardDimension(dimension, amount);
        dirty |= credited > 0;
        var after = progress.dimension(dimension);
        if (after.step() != before.step()) {
            boolean discountMadeADifference = netherReward
                && rule.advance(before.step(), after.earned(), progress.earnedXp(), progress.settings(), 0) < after.step();
            travel.applyBorder(progress, level);
            var message = FrontierNotice.dimensionExpanded(dimension, after.bounds(rule).width());
            level.players().forEach(p -> p.sendOverlayMessage(message));
            if (WorldAdvancements.dimensionGoalCount(progress) > dimensionGoals) {
                syncWorldAdvancements();
            }
            if (discountMadeADifference) {
                grantAdvancement(player, SurvivalGoal.WAYFINDERS_BREAKTHROUGH.path(), "nether_discount");
            }
        }
        return credited;
    }

    public long award(UUID player, long amount) {
        return awardWorld(() -> progress.award(player, amount));
    }

    long completeSiege(long now, SiegeRules rules) {
        long reward = awardWorld(() -> progress.completeSiege(now, rules));
        dirty = true;
        flush();
        return reward;
    }

    long completeGuardian() {
        long reward = awardWorld(progress::completeGuardian);
        dirty = true;
        flush();
        return reward;
    }

    private long awardWorld(LongSupplier credit) {
        return awardWorld(credit, false);
    }

    private long awardWorld(LongSupplier credit, boolean saved) {
        if (progress == null) {
            throw new IllegalStateException("Frontier progression is inactive.");
        }
        int previousWidth = progress.width();
        String previousStage = progress.stage().stage();
        boolean expansionReady = expansionReady();
        int dimensionGoals = WorldAdvancements.dimensionGoalCount(progress);
        long credited = credit.getAsLong();
        dirty |= credited > 0 && !saved;
        if (credited > 0) {
            travel.applyBorders(progress);
        }
        updateTerritory(previousWidth, previousStage, expansionReady, dimensionGoals);
        return credited;
    }

    public void changeDifficulty(String choice, boolean confirmed) {
        int previousWidth = progress.width();
        String previousStage = progress.stage().stage();
        boolean expansionReady = expansionReady();
        int dimensionGoals = WorldAdvancements.dimensionGoalCount(progress);
        progress.changeDifficulty(choice, confirmed);
        dirty = true;
        travel.applyBorders(progress);
        updateTerritory(previousWidth, previousStage, expansionReady, dimensionGoals);
    }

    public void expand(TerritoryBounds.Edge edge, int expectedAllocation) throws IOException {
        var expanded = progress.expandedCopy(edge, expectedAllocation);
        saveTerritoryChange(expanded, FrontierNotice.territory(null, expanded.width(), expanded.depth()));
    }

    public void claim(ChunkCell cell, long quotedCost, ServerPlayer player) throws IOException {
        var expanded = progress.claimedCopy(cell, quotedCost);
        boolean discountedNeighbor = progress.chunkMap().size() > 0 && quotedCost < progress.settings().chunkRules().cost();
        saveTerritoryChange(expanded, FrontierNotice.chunkClaimed(cell));
        if (discountedNeighbor && player != null && eligible(player)) {
            grantAdvancement(player, SurvivalGoal.SURVEYED_CLAIM.path(), "discounted_neighbor");
        }
    }

    public void purchaseUpgrade(String id, long quotedCost, ServerPlayer player) throws IOException {
        var definition = progress.upgrade(id);
        if (definition != null && !extensions.available(definition)) {
            throw new IllegalStateException("The add-on ability for this world upgrade is unavailable.");
        }
        var access = player == null ? null : lastNexus.get(player.getUUID());
        var tier = player == null ? NexusTier.highest() : NexusTier.BASIC;
        boolean fromOutpost = false;
        if (access != null && access.level() == player.level() && player.isWithinBlockInteractionRange(access.position(), 0)
            && access.level().getBlockState(access.position()).getBlock() instanceof NexusBlock nexus) {
            tier = nexus.tier();
            fromOutpost = eligible(player) && access.level() == server.overworld() && inTerritory(access.level(), access.position())
                && SurvivalAdvancements.reachedTrailDistance(access.position(), progress.origin());
        }
        var upgraded = progress.purchasedUpgradeCopy(id, quotedCost, tier);
        saveTerritoryChange(upgraded, FrontierNotice.message(Component.translatable("frontierunbound.nexus.acquired"),
            Component.literal(definition.name())));
        if (fromOutpost) {
            grantAdvancement(player, SurvivalGoal.OUTPOST_INVESTMENT.path(), "outpost_purchase");
        }
    }

    private void saveTerritoryChange(WorldProgress expanded, Component message) throws IOException {
        var previousNether = progress.dimension(DimensionRules.NETHER);
        storeProgress(expanded);
        applyBorder(false);
        if (!Objects.equals(previousNether, progress.dimension(DimensionRules.NETHER))) {
            travel.applyBorders(progress);
        }
        var overview = ProgressOverview.from(progress);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncDashboard(player, overview);
            player.sendOverlayMessage(message);
        }
        syncWorldAdvancements();
    }

    private void storeProgress(WorldProgress next) throws IOException {
        ProgressFiles.writeWorld(save, next);
        progress = next;
        dirty = false;
        saveFailed = false;
    }

    private boolean expansionReady() {
        return progress.directionalExpansionReady() || progress.chunkUnlockReady();
    }

    private void updateTerritory(int previousWidth, String previousStage, boolean wasReady, int dimensionGoals) {
        boolean expanded = progress.width() != previousWidth;
        boolean reachedStage = !progress.stage().stage().equals(previousStage);
        if (expanded) {
            applyBorder(true);
        }
        boolean unlocked = !wasReady && expansionReady();
        if (expanded || reachedStage || unlocked) {
            String stage = reachedStage ? progress.stage().name() : null;
            Component message;
            if (progress.chunkMap() != null) {
                message = FrontierNotice.chunkProgress(stage, unlocked);
            } else {
                message = unlocked ? FrontierNotice.expansionReady(stage)
                    : FrontierNotice.territory(stage, progress.width(), progress.depth());
            }
            server.getPlayerList().getPlayers().forEach(player -> player.sendOverlayMessage(message));
            var overview = ProgressOverview.from(progress);
            server.getPlayerList().getPlayers().forEach(player -> syncDashboard(player, overview));
        }
        if (expanded || reachedStage || WorldAdvancements.dimensionGoalCount(progress) > dimensionGoals) {
            syncWorldAdvancements();
        }
    }

    private void syncWorldAdvancements() {
        var completed = WorldAdvancements.completed(progress);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncAdvancements(player, completed);
        }
    }

    private void syncAdvancements(ServerPlayer player) {
        syncAdvancements(player, WorldAdvancements.completed(progress));
    }

    private void syncAdvancements(ServerPlayer player, List<String> completed) {
        var milestones = progress.settings().milestones();
        for (int index = 0; index <= progress.milestone(); index++) {
            String id = milestones.get(index).stage();
            if (id != null) {
                grantAdvancement(player, "progression/" + id, "frontier_stage");
            }
        }
        for (String id : completed) {
            grantAdvancement(player, id, "frontier_goal");
        }
        syncPrestigeAdvancements(player);
    }

    private void syncPrestigeAdvancements(ServerPlayer player) {
        for (Rank rank : Rank.values()) {
            if (progress.hasPrestigeRank(player.getUUID(), rank)) {
                grantAdvancement(player, "prestige/" + rank.id(), "rank_claimed");
            }
        }
    }

    private void grantAdvancement(ServerPlayer player, String id, String criterion) {
        var advancement = server.getAdvancements().get(Identifier.fromNamespaceAndPath(MOD_ID, id));
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
            player.getAdvancements().award(advancement, criterion);
        }
    }

    public void flush() {
        if (dirty) {
            try {
                ProgressFiles.writeWorld(save, progress);
                dirty = false;
                saveFailed = false;
            } catch (IOException e) {
                if (!saveFailed) {
                    LOG.error("Could not save Frontier progression to {}", save, e);
                }
                saveFailed = true;
            }
        }
    }

    public boolean allowsOriginSurvey(ServerLevel level, BlockPos pos) {
        if (progress == null || level != server.overworld() || Math.max(progress.width(), progress.depth()) >= 16) {
            return false;
        }
        var origin = progress.origin();
        return pos.getX() == origin.x() && pos.getZ() == origin.z() && Math.abs(pos.getY() - origin.y()) <= 2;
    }

    private static boolean eligible(ServerPlayer player) {
        return !player.isCreative() && !player.isSpectator();
    }

    private boolean inTerritory(ServerLevel level, BlockPos pos) {
        return level == server.overworld() ? level.getWorldBorder().isWithinBounds(pos)
            : permitsInteraction(level, pos);
    }

    private record AdvancementClaim(UUID player, String id, Component title) {}

    private record NexusAccess(ServerLevel level, BlockPos position) {
    }

    private record SafePosition(ServerLevel level, Vec3 position) {
    }

    private record Observation(String dimension, String biome) {
    }
}
