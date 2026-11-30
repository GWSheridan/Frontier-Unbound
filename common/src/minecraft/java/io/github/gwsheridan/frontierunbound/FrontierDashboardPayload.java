package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.CompetitiveProgress;
import io.github.gwsheridan.frontierunbound.progression.ChunkMap;
import io.github.gwsheridan.frontierunbound.progression.ChunkRules;
import io.github.gwsheridan.frontierunbound.progression.ChunkTerritory;
import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets;
import io.github.gwsheridan.frontierunbound.progression.DimensionOverview;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.github.gwsheridan.frontierunbound.progression.TeamLedger;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.IndividualProgress;
import io.github.gwsheridan.frontierunbound.progression.HybridProgress;
import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition;
import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import io.netty.handler.codec.DecoderException;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record FrontierDashboardPayload(ProgressOverview overview, long contribution, List<DimensionOverview> dimensions,
                                       List<UpgradeOption> upgrades, NexusTier openNexus, int furnaceCap, int furnaceRemaining,
                                       List<WorldChallenge.Status> challenges, List<CustomWorldChallenge.Status> customChallenges,
                                       TeamLedger.View team,
                                       IndividualProgress.View individual, CompetitiveProgress.View competition,
                                       HybridProgress.View hybrid, PrestigeProgress.View prestige)
    implements CustomPacketPayload {
    public static final Type<FrontierDashboardPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "dashboard_v33"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FrontierDashboardPayload> CODEC =
        StreamCodec.of((buffer, value) -> value.write(buffer), FrontierDashboardPayload::read);
    public static final FrontierDashboardPayload INACTIVE =
        new FrontierDashboardPayload(null, 0, List.of(), List.of(), null, 0, 0, List.of(), List.of(),
            null, null, null, null, null);

    public FrontierDashboardPayload openingNexus(NexusTier tier) {
        return new FrontierDashboardPayload(overview, contribution, dimensions, upgrades, tier, furnaceCap,
            furnaceRemaining, challenges, customChallenges, team, individual, competition, hybrid, prestige);
    }

    @Override
    public Type<FrontierDashboardPayload> type() {
        return TYPE;
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(openNexus != null);
        if (openNexus != null) {
            buffer.writeEnum(openNexus);
        }
        buffer.writeBoolean(overview != null);
        if (overview == null) {
            return;
        }
        buffer.writeUtf(overview.stage(), 80);
        buffer.writeEnum(overview.difficulty());
        buffer.writeUtf(overview.difficultyPresetName() == null ? "" : overview.difficultyPresetName(), DifficultyPresets.MAX_NAME);
        buffer.writeVarInt(overview.width());
        buffer.writeInt(overview.originX());
        buffer.writeInt(overview.originZ());
        buffer.writeVarLong(overview.earned());
        buffer.writeVarLong(overview.spendable());
        buffer.writeVarInt(overview.nextWidth());
        buffer.writeVarLong(overview.expansionXp());
        buffer.writeUtf(overview.nextStage(), 80);
        buffer.writeVarLong(overview.stageXp());
        var bounds = overview.bounds();
        buffer.writeBoolean(bounds != null);
        if (bounds != null) {
            buffer.writeInt(bounds.minX());
            buffer.writeInt(bounds.minZ());
            buffer.writeInt(bounds.maxX());
            buffer.writeInt(bounds.maxZ());
            buffer.writeVarInt(overview.allocatedWidth());
            buffer.writeBoolean(overview.expansionReady());
        }
        var map = overview.chunkMap();
        buffer.writeBoolean(map != null);
        if (map != null) {
            buffer.writeVarLong(map.rules().bootstrapCost());
            buffer.writeVarLong(map.rules().cost());
            buffer.writeVarInt(map.rules().maxChunks());
            buffer.writeEnum(map.rules().adjacency());
            buffer.writeVarInt(map.size());
            for (var cell : map.territory().unlocked()) {
                buffer.writeVarInt(cell.x());
                buffer.writeVarInt(cell.z());
            }
        }
        buffer.writeVarLong(contribution);
        buffer.writeVarInt(dimensions.size());
        for (var dimension : dimensions) {
            buffer.writeUtf(dimension.id(), 256);
            buffer.writeBoolean(dimension.mode() != null);
            if (dimension.mode() != null) {
                buffer.writeEnum(dimension.mode());
                buffer.writeBoolean(dimension.accessible());
                buffer.writeBoolean(dimension.visited());
                buffer.writeVarInt(dimension.width());
                buffer.writeVarLong(dimension.earned());
                buffer.writeVarLong(dimension.spendable());
                buffer.writeVarLong(dimension.entryXp());
                buffer.writeVarInt(dimension.nextWidth());
                buffer.writeVarLong(dimension.nextXp());
                buffer.writeVarLong(dimension.nextOverworldXp());
            }
        }
        buffer.writeVarInt(upgrades.size());
        for (var option : upgrades) {
            var definition = option.definition();
            buffer.writeUtf(definition.id(), UpgradeDefinition.MAX_ID);
            buffer.writeUtf(definition.name(), UpgradeDefinition.MAX_NAME);
            buffer.writeEnum(definition.branch());
            buffer.writeEnum(definition.tier());
            buffer.writeVarLong(definition.price());
            buffer.writeEnum(definition.effect());
            buffer.writeVarInt(definition.value());
            buffer.writeVarInt(definition.requires().size());
            for (String id : definition.requires()) {
                buffer.writeUtf(id, UpgradeDefinition.MAX_ID);
            }
            buffer.writeEnum(option.status());
            buffer.writeVarLong(option.projectedCost());
        }
        buffer.writeVarInt(furnaceCap);
        buffer.writeVarInt(furnaceRemaining);
        buffer.writeVarInt(challenges.size());
        for (var status : challenges) {
            buffer.writeEnum(status.challenge());
            buffer.writeVarInt(status.count());
            buffer.writeVarInt(status.rule().target());
            buffer.writeVarInt(status.rule().xp());
        }
        buffer.writeVarInt(customChallenges.size());
        for (var status : customChallenges) {
            var definition = status.definition();
            buffer.writeUtf(definition.id(), CustomWorldChallenge.MAX_ID);
            buffer.writeUtf(definition.name(), CustomWorldChallenge.MAX_NAME);
            buffer.writeUtf(definition.description(), CustomWorldChallenge.MAX_DESCRIPTION);
            buffer.writeEnum(definition.trigger());
            buffer.writeUtf(definition.entry(), CustomWorldChallenge.MAX_ENTRY);
            buffer.writeVarInt(definition.rule().target());
            buffer.writeVarInt(definition.rule().xp());
            buffer.writeVarInt(status.count());
        }
        buffer.writeBoolean(team != null);
        if (team != null) {
            buffer.writeUtf(team.id(), TeamLedger.MAX_NAME);
            buffer.writeBoolean(team.owner());
            buffer.writeVarInt(team.members());
            buffer.writeVarLong(team.earned());
            buffer.writeVarLong(team.contribution());
            buffer.writeVarInt(team.reach());
            buffer.writeUtf(team.stage(), 80);
            buffer.writeVarLong(team.nextXp());
            buffer.writeVarInt(team.leaderboard().size());
            for (var standing : team.leaderboard()) {
                buffer.writeUtf(standing.id(), TeamLedger.MAX_NAME);
                buffer.writeVarLong(standing.earned());
                buffer.writeVarInt(standing.reach());
            }
            buffer.writeVarInt(team.invites().size());
            for (var invite : team.invites()) {
                buffer.writeUtf(invite, TeamLedger.MAX_NAME);
            }
        }
        buffer.writeBoolean(individual != null);
        if (individual != null) {
            buffer.writeVarLong(individual.earned());
            buffer.writeVarInt(individual.reach());
            buffer.writeUtf(individual.stage(), 80);
            buffer.writeVarInt(individual.nextReach());
            buffer.writeVarLong(individual.nextXp());
        }
        buffer.writeBoolean(competition != null);
        if (competition != null) {
            buffer.writeEnum(competition.format());
            buffer.writeUtf(competition.entrant(), CompetitiveProgress.MAX_NAME);
            buffer.writeVarInt(competition.reach());
            buffer.writeVarLong(competition.area());
            buffer.writeVarLong(competition.earned());
            buffer.writeVarInt(competition.rank());
            buffer.writeVarLong(competition.nextXp());
            buffer.writeVarInt(competition.leaders().size());
            for (var row : competition.leaders()) {
                buffer.writeVarInt(row.rank());
                buffer.writeUtf(row.name(), CompetitiveProgress.MAX_NAME);
                buffer.writeVarLong(row.area());
                buffer.writeVarLong(row.earned());
            }
        }
        buffer.writeBoolean(hybrid != null);
        if (hybrid != null) {
            buffer.writeVarLong(hybrid.earned());
            buffer.writeVarInt(hybrid.claimMask());
        }
        buffer.writeEnum(prestige.rank());
        buffer.writeEnum(prestige.status());
        buffer.writeVarLong(prestige.earned());
        buffer.writeVarLong(prestige.required());
    }

    private static FrontierDashboardPayload read(RegistryFriendlyByteBuf buffer) {
        NexusTier openNexus = buffer.readBoolean() ? buffer.readEnum(NexusTier.class) : null;
        if (!buffer.readBoolean()) {
            return openNexus == null ? INACTIVE : INACTIVE.openingNexus(openNexus);
        }
        String stage = buffer.readUtf(80);
        var difficulty = buffer.readEnum(Difficulty.class);
        String difficultyPresetName = buffer.readUtf(DifficultyPresets.MAX_NAME);
        int width = buffer.readVarInt();
        int originX = buffer.readInt();
        int originZ = buffer.readInt();
        long earned = buffer.readVarLong();
        long spendable = buffer.readVarLong();
        int nextWidth = buffer.readVarInt();
        long expansionXp = buffer.readVarLong();
        String nextStage = buffer.readUtf(80);
        long stageXp = buffer.readVarLong();
        var bounds = buffer.readBoolean()
            ? new TerritoryBounds(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()) : null;
        int allocated = bounds == null ? width : buffer.readVarInt();
        boolean ready = bounds != null && buffer.readBoolean();
        ChunkMap map = buffer.readBoolean() ? readChunks(buffer) : null;
        var overview = new ProgressOverview(stage, difficulty, width, originX, originZ, earned, spendable, nextWidth,
            expansionXp, nextStage, stageXp, bounds == null ? width : bounds.depth(), bounds, allocated, ready, map,
            difficultyPresetName.isEmpty() ? null : difficultyPresetName);
        long contribution = buffer.readVarLong();
        int count = buffer.readVarInt();
        if (count < 0 || count > DimensionRules.MAX_DIMENSIONS) {
            throw new DecoderException("Invalid Frontier dimension count");
        }
        var dimensions = new ArrayList<DimensionOverview>(count);
        for (int i = 0; i < count; i++) {
            String id = buffer.readUtf(256);
            dimensions.add(buffer.readBoolean()
                ? new DimensionOverview(id, buffer.readEnum(DimensionRules.Mode.class), buffer.readBoolean(),
                    buffer.readBoolean(), buffer.readVarInt(), buffer.readVarLong(), buffer.readVarLong(), buffer.readVarLong(),
                    buffer.readVarInt(), buffer.readVarLong(), buffer.readVarLong())
                : new DimensionOverview(id, null, true, false, 0, 0, 0, 0, 0, 0, 0));
        }
        int upgradesCount = buffer.readVarInt();
        if (upgradesCount < 0 || upgradesCount > UpgradeDefinition.MAX_UPGRADES) {
            throw new DecoderException("Invalid Frontier upgrade count");
        }
        var upgrades = new ArrayList<UpgradeOption>(upgradesCount);
        for (int i = 0; i < upgradesCount; i++) {
            String id = buffer.readUtf(UpgradeDefinition.MAX_ID);
            String name = buffer.readUtf(UpgradeDefinition.MAX_NAME);
            var branch = buffer.readEnum(UpgradeDefinition.Branch.class);
            var tier = buffer.readEnum(NexusTier.class);
            long price = buffer.readVarLong();
            var effect = buffer.readEnum(UpgradeDefinition.Effect.class);
            int value = buffer.readVarInt();
            int requiredCount = buffer.readVarInt();
            if (requiredCount < 0 || requiredCount > UpgradeDefinition.MAX_REQUIREMENTS) {
                throw new DecoderException("Invalid Frontier upgrade prerequisite count");
            }
            var requires = new ArrayList<String>(requiredCount);
            for (int j = 0; j < requiredCount; j++) {
                requires.add(buffer.readUtf(UpgradeDefinition.MAX_ID));
            }
            var definition = new UpgradeDefinition(id, name, branch, tier, price, effect, value, requires);
            upgrades.add(new UpgradeOption(definition, buffer.readEnum(UpgradeDefinition.Status.class), buffer.readVarLong()));
        }
        int furnaceCap = buffer.readVarInt();
        int furnaceRemaining = buffer.readVarInt();
        if (furnaceCap <= 0 || furnaceRemaining < 0 || furnaceRemaining > furnaceCap) {
            throw new DecoderException("Invalid Frontier furnace allowance");
        }
        int challengeCount = buffer.readVarInt();
        if (challengeCount < 0 || challengeCount > WorldChallenge.CATALOG.size()) {
            throw new DecoderException("Invalid Frontier world challenge count");
        }
        var challenges = new ArrayList<WorldChallenge.Status>(challengeCount);
        int lastChallenge = -1;
        for (int i = 0; i < challengeCount; i++) {
            var challenge = buffer.readEnum(WorldChallenge.class);
            if (challenge.ordinal() <= lastChallenge) {
                throw new DecoderException("Invalid Frontier world challenge order");
            }
            lastChallenge = challenge.ordinal();
            int progress = buffer.readVarInt();
            var rule = new WorldChallenge.Rule(buffer.readVarInt(), buffer.readVarInt());
            challenges.add(new WorldChallenge.Status(challenge, progress, rule));
        }
        var customChallenges = readCustomChallenges(buffer);
        TeamLedger.View team = buffer.readBoolean() ? readTeam(buffer) : null;
        IndividualProgress.View individual = buffer.readBoolean() ? readIndividual(buffer) : null;
        CompetitiveProgress.View competition = buffer.readBoolean() ? readCompetition(buffer) : null;
        HybridProgress.View hybrid = buffer.readBoolean() ? readHybrid(buffer, contribution) : null;
        var prestige = readPrestige(buffer, contribution);
        int modes = (team != null ? 1 : 0) + (individual != null ? 1 : 0) + (competition != null ? 1 : 0)
            + (hybrid != null ? 1 : 0);
        if (modes > 1) {
            throw new DecoderException("Multiple active Frontier multiplayer modes");
        }
        return new FrontierDashboardPayload(overview, contribution, List.copyOf(dimensions), List.copyOf(upgrades),
            openNexus, furnaceCap, furnaceRemaining, List.copyOf(challenges), customChallenges,
            team, individual, competition, hybrid, prestige);
    }

    private static List<CustomWorldChallenge.Status> readCustomChallenges(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 0 || size > CustomWorldChallenge.MAX_CHALLENGES) {
            throw new DecoderException("Invalid custom world challenge count");
        }
        var challenges = new ArrayList<CustomWorldChallenge.Status>(size);
        var ids = new HashSet<String>();
        for (int i = 0; i < size; i++) {
            String id = buffer.readUtf(CustomWorldChallenge.MAX_ID);
            if (!ids.add(id)) {
                throw new DecoderException("Duplicate custom world challenge ID");
            }
            String name = buffer.readUtf(CustomWorldChallenge.MAX_NAME);
            String description = buffer.readUtf(CustomWorldChallenge.MAX_DESCRIPTION);
            var trigger = buffer.readEnum(CustomWorldChallenge.Trigger.class);
            String entry = buffer.readUtf(CustomWorldChallenge.MAX_ENTRY);
            var rule = new WorldChallenge.Rule(buffer.readVarInt(), buffer.readVarInt());
            var definition = new CustomWorldChallenge(id, name, description, trigger, entry, rule);
            challenges.add(new CustomWorldChallenge.Status(definition, buffer.readVarInt()));
        }
        return List.copyOf(challenges);
    }

    private static PrestigeProgress.View readPrestige(RegistryFriendlyByteBuf buffer, long contribution) {
        var rank = buffer.readEnum(PrestigeProgress.Rank.class);
        var status = buffer.readEnum(PrestigeProgress.Status.class);
        long earned = buffer.readVarLong();
        long required = buffer.readVarLong();
        if (earned < 0 || earned > contribution || required < 0
            || status == PrestigeProgress.Status.COLLECTING && earned >= required
            || status == PrestigeProgress.Status.READY && earned < required
            || status == PrestigeProgress.Status.CLAIMED && rank.next() != null
            || status == PrestigeProgress.Status.NEEDS_UNBOUND && (rank != PrestigeProgress.Rank.WORLD_EXPLORER || earned != 0)) {
            throw new DecoderException("Invalid Frontier Prestige progress");
        }
        return new PrestigeProgress.View(rank, status, earned, required);
    }

    private static HybridProgress.View readHybrid(RegistryFriendlyByteBuf buffer, long contribution) {
        long earned = buffer.readVarLong();
        int claimed = buffer.readVarInt();
        var view = new HybridProgress.View(earned, claimed);
        if (earned < 0 || earned > contribution || (claimed & ~HybridProgress.Reward.ALL_BITS) != 0
            || HybridProgress.Reward.ALL.stream().anyMatch(reward -> view.claimed(reward) && earned < reward.requirement())) {
            throw new DecoderException("Invalid Frontier Hybrid contribution or reward");
        }
        return view;
    }

    private static CompetitiveProgress.View readCompetition(RegistryFriendlyByteBuf buffer) {
        var format = buffer.readEnum(CompetitiveProgress.Format.class);
        String entrant = buffer.readUtf(CompetitiveProgress.MAX_NAME);
        int reach = readReach(buffer);
        long area = buffer.readVarLong();
        long earned = buffer.readVarLong();
        int rank = buffer.readVarInt();
        long nextXp = buffer.readVarLong();
        int count = buffer.readVarInt();
        if (area < 0 || area > (long) reach * reach || earned < 0 || rank < 0 || nextXp < 0
            || nextXp > 0 && nextXp <= earned || count < 0 || count > CompetitiveProgress.MAX_ROWS) {
            throw new DecoderException("Invalid Frontier competition view");
        }
        var leaders = new ArrayList<CompetitiveProgress.Standing>(count);
        long lastArea = Long.MAX_VALUE;
        int lastRank = 0;
        for (int index = 0; index < count; index++) {
            int standing = buffer.readVarInt();
            String name = buffer.readUtf(CompetitiveProgress.MAX_NAME);
            long size = buffer.readVarLong();
            long points = buffer.readVarLong();
            if (size < 0 || size > lastArea || points < 0 || name.isBlank()
                || standing != (size == lastArea ? lastRank : index + 1)) {
                throw new DecoderException("Invalid Frontier competition standing");
            }
            lastArea = size;
            lastRank = standing;
            leaders.add(new CompetitiveProgress.Standing(standing, name, size, points));
        }
        return new CompetitiveProgress.View(format, entrant, reach, area, earned, rank, nextXp, List.copyOf(leaders));
    }

    private static IndividualProgress.View readIndividual(RegistryFriendlyByteBuf buffer) {
        long earned = buffer.readVarLong();
        int reach = readReach(buffer);
        String stage = buffer.readUtf(80);
        int nextReach = buffer.readVarInt();
        long nextXp = buffer.readVarLong();
        if (earned < 0 || stage.isBlank() || (nextReach == 0 ? nextXp != 0
            : nextReach <= reach || nextReach > FrontierSettings.VANILLA_WIDTH || nextXp <= earned)) {
            throw new DecoderException("Invalid Frontier individual progression view");
        }
        return new IndividualProgress.View(earned, reach, stage, nextReach, nextXp);
    }

    private static TeamLedger.View readTeam(RegistryFriendlyByteBuf buffer) {
        String id = buffer.readUtf(TeamLedger.MAX_NAME);
        boolean owner = buffer.readBoolean();
        int members = buffer.readVarInt();
        long earned = buffer.readVarLong();
        long contribution = buffer.readVarLong();
        int reach = readReach(buffer);
        String stage = buffer.readUtf(80);
        long nextXp = buffer.readVarLong();
        if (members < 0 || members > TeamLedger.MAX_MEMBERS || id.isEmpty() != (members == 0)
            || owner && members == 0 || earned < 0 || contribution < 0 || contribution > earned || nextXp < 0) {
            throw new DecoderException("Invalid Frontier team view");
        }
        int count = readTeamCount(buffer);
        var leaderboard = new ArrayList<TeamLedger.Standing>(count);
        for (int i = 0; i < count; i++) {
            String name = buffer.readUtf(TeamLedger.MAX_NAME);
            long score = buffer.readVarLong();
            if (name.isEmpty() || score < 0) {
                throw new DecoderException("Invalid Frontier team standing");
            }
            leaderboard.add(new TeamLedger.Standing(name, score, readReach(buffer)));
        }
        int inviteCount = readTeamCount(buffer);
        var invites = new ArrayList<String>(inviteCount);
        for (int i = 0; i < inviteCount; i++) {
            invites.add(buffer.readUtf(TeamLedger.MAX_NAME));
        }
        return new TeamLedger.View(id, owner, members, earned, contribution, reach, stage, nextXp,
            List.copyOf(leaderboard), List.copyOf(invites));
    }

    private static int readTeamCount(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > TeamLedger.MAX_LEADERS) {
            throw new DecoderException("Invalid Frontier team list count");
        }
        return count;
    }

    private static int readReach(RegistryFriendlyByteBuf buffer) {
        int reach = buffer.readVarInt();
        if (reach < 1 || reach > FrontierSettings.VANILLA_WIDTH) {
            throw new DecoderException("Invalid Frontier reach");
        }
        return reach;
    }

    private static ChunkMap readChunks(RegistryFriendlyByteBuf buffer) {
        var rules = new ChunkRules(buffer.readVarLong(), buffer.readVarLong(), buffer.readVarInt(),
            buffer.readEnum(ChunkRules.Adjacency.class));
        int count = buffer.readVarInt();
        if (count < 0 || count > rules.maxChunks()) {
            throw new DecoderException("Invalid Frontier chunk count");
        }
        var cells = new HashSet<ChunkCell>();
        for (int i = 0; i < count; i++) {
            if (!cells.add(new ChunkCell(buffer.readVarInt(), buffer.readVarInt()))) {
                throw new DecoderException("Duplicate Frontier chunk");
            }
        }
        return new ChunkMap(new ChunkTerritory(cells), rules);
    }

    public record UpgradeOption(UpgradeDefinition definition, UpgradeDefinition.Status status, long projectedCost) {
    }
}
