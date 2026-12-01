package io.github.gwsheridan.frontierunbound;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class FrontierCommands {
    static final DynamicCommandExceptionType ERROR =
        new DynamicCommandExceptionType(message -> Component.literal(message.toString()));

    private FrontierCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("frontier")
            .executes(context -> stats(context.getSource()))
            .then(literal("help").executes(context -> help(context.getSource())))
            .then(literal("stats").executes(context -> stats(context.getSource())))
            .then(literal("border").executes(context -> stats(context.getSource())))
            .then(literal("level").executes(context -> stats(context.getSource())))
            .then(literal("leaderboard").executes(context -> leaderboard(context.getSource())))
            .then(encounter("siege", FrontierServer::siege))
            .then(encounter("guardian", FrontierServer::guardian))
            .then(FrontierTeamCommands.root())
            .then(FrontierIndividualCommands.root())
            .then(FrontierCompetitiveCommands.root())
            .then(FrontierHybridCommands.root())
            .then(FrontierPrestigeCommands.root())
            .then(literal("return").executes(context -> returnToOverworld(context.getSource())))
            .then(literal("upgrade").requires(FrontierCommands::canExpand)
                .then(argument("upgrade", StringArgumentType.string()).suggests((context, builder) -> {
                    var frontier = FrontierServer.get(context.getSource().getServer());
                    if (frontier != null && frontier.progress() != null) {
                        for (var definition : frontier.progress().settings().upgrades()) {
                            String argument = StringArgumentType.escapeIfRequired(definition.id());
                            if (argument.startsWith(builder.getRemainingLowerCase())
                                || definition.id().startsWith(builder.getRemainingLowerCase())) {
                                builder.suggest(argument);
                            }
                        }
                    }
                    return builder.buildFuture();
                }).then(argument("quotedCost", LongArgumentType.longArg(1))
                    .executes(context -> purchaseUpgrade(context.getSource(), StringArgumentType.getString(context, "upgrade"),
                        LongArgumentType.getLong(context, "quotedCost"))))))
            .then(literal("claim").requires(FrontierCommands::canExpand)
                .then(argument("chunkX", IntegerArgumentType.integer()).then(argument("chunkZ", IntegerArgumentType.integer())
                    .then(argument("quotedCost", LongArgumentType.longArg(1)).executes(context -> claim(context.getSource(),
                        new ChunkCell(IntegerArgumentType.getInteger(context, "chunkX"), IntegerArgumentType.getInteger(context, "chunkZ")),
                        LongArgumentType.getLong(context, "quotedCost")))))))
            .then(literal("expand").requires(FrontierCommands::canExpand)
                .then(argument("direction", StringArgumentType.word()).suggests((context, builder) -> {
                    for (var edge : TerritoryBounds.Edge.values()) {
                        if (edge.id().startsWith(builder.getRemainingLowerCase())) {
                            builder.suggest(edge.id());
                        }
                    }
                    return builder.buildFuture();
                }).then(argument("preview", IntegerArgumentType.integer(1)).executes(context ->
                    expand(context.getSource(), StringArgumentType.getString(context, "direction"),
                        IntegerArgumentType.getInteger(context, "preview"))))))
            .then(literal("admin")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_ADMIN))
                .then(literal("activate")
                    .executes(context -> say(context.getSource(), "Activation restricts Overworld access. Review the starting width and gather online players at world spawn before running /frontier admin activate confirm."))
                    .then(literal("confirm").executes(context -> activate(context.getSource()))))
                .then(literal("validate").executes(context -> validate(context.getSource())))
                .then(literal("debug").executes(context -> debug(context.getSource())))
                .then(literal("rewards").executes(context ->
                    say(context.getSource(), session(context.getSource()).datapackBlockRewardStatus())))
                .then(literal("backup").executes(context -> backup(context.getSource())))
                .then(literal("export").executes(context -> export(context.getSource())))
                .then(literal("dimensionxp").then(argument("dimension", DimensionArgument.dimension())
                    .then(argument("amount", LongArgumentType.longArg(1)).executes(context ->
                        addDimensionXp(context.getSource(), DimensionArgument.getDimension(context, "dimension"),
                            LongArgumentType.getLong(context, "amount"))))))
                .then(literal("addxp").then(argument("amount", LongArgumentType.longArg(1))
                    .executes(context -> addXp(context.getSource(), null, LongArgumentType.getLong(context, "amount")))
                    .then(argument("player", EntityArgument.player())
                        .executes(context -> addXp(context.getSource(), EntityArgument.getPlayer(context, "player").getUUID(),
                            LongArgumentType.getLong(context, "amount"))))))
                .then(literal("difficulty").then(argument("preset", StringArgumentType.string())
                    .suggests((context, builder) -> {
                        var frontier = FrontierServer.get(context.getSource().getServer());
                        var progress = frontier == null ? null : frontier.progress();
                        List<String> choices = progress == null
                            ? Arrays.stream(Difficulty.values()).map(Difficulty::id).toList() : progress.settings().difficultyChoices();
                        for (String value : choices) {
                            String argument = StringArgumentType.escapeIfRequired(value);
                            if (argument.startsWith(builder.getRemainingLowerCase()) || value.startsWith(builder.getRemainingLowerCase())) {
                                builder.suggest(argument);
                            }
                        }
                        return builder.buildFuture();
                    })
                    .executes(context -> difficulty(context.getSource(), StringArgumentType.getString(context, "preset"), false))
                    .then(literal("confirm").executes(context ->
                        difficulty(context.getSource(), StringArgumentType.getString(context, "preset"), true)))))));
    }

    private enum EncounterAction { STATUS, JOIN, LEAVE, OPEN, START, STOP }

    private static LiteralArgumentBuilder<CommandSourceStack> encounter(String name, Function<FrontierServer, FrontierEncounter> event) {
        var root = literal(name).executes(context -> encounter(context.getSource(), event, EncounterAction.STATUS));
        for (var action : EncounterAction.values()) {
            var command = literal(action.name().toLowerCase(Locale.ROOT))
                .executes(context -> encounter(context.getSource(), event, action));
            if (action == EncounterAction.OPEN || action == EncounterAction.START || action == EncounterAction.STOP) {
                command.requires(FrontierCommands::canExpand);
            }
            root.then(command);
        }
        return root;
    }

    private static int encounter(CommandSourceStack source, Function<FrontierServer, FrontierEncounter> event,
                                 EncounterAction command) throws CommandSyntaxException {
        var encounter = event.apply(active(source));
        try {
            var response = switch (command) {
                case STATUS -> encounter.status();
                case JOIN -> encounter.join(source.getPlayerOrException());
                case LEAVE -> encounter.leave(source.getPlayerOrException());
                case OPEN -> encounter.open(source.getPlayerOrException());
                case START -> encounter.start();
                case STOP -> encounter.stop();
            };
            source.sendSuccess(() -> response, false);
            return 1;
        } catch (IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int returnToOverworld(CommandSourceStack source) throws CommandSyntaxException {
        try {
            return active(source).returnToOverworld(source.getPlayerOrException()) ? 1 : 0;
        } catch (IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int addDimensionXp(CommandSourceStack source, ServerLevel level, long amount) throws CommandSyntaxException {
        try {
            var frontier = active(source);
            long credited = frontier.awardDimension(level, amount);
            frontier.flush();
            return say(source, "Granted " + credited + " local Frontier XP in " + FrontierDimensionTravel.id(level) + ".");
        } catch (IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int stats(CommandSourceStack source) throws CommandSyntaxException {
        var frontier = session(source);
        var progress = frontier.progress();
        if (progress == null) {
            if (frontier.loadError() != null) {
                throw ERROR.create(frontier.loadError());
            }
            return say(source, "Frontier progression is inactive in this world.");
        }
        var settings = progress.settings();
        var map = progress.chunkMap();
        if (map != null) {
            String territory = map.territory().bootstrap() ? "1 × 1 starting column"
                : map.size() + " unlocked chunks";
            String next = map.full() ? "Chunk limit reached." : "Next unlock costs " + map.cost() + " FXP.";
            return say(source, "%s · %s · %s · %d FXP earned · %d spendable. %s".formatted(
                progress.stage().name(), settings.difficultyChoice(), territory, progress.earnedXp(), progress.spendableXp(), next));
        }
        var milestones = settings.milestones();
        int next = progress.bounds() == null ? progress.milestone() + 1 : progress.nextDirectionalMilestone();
        String nextExpansion = next < 0 || next == milestones.size() ? "All territory growth allocated."
            : next <= progress.milestone() ? "Expansion available in the Frontier Dashboard."
            : "Next milestone at " + settings.requirement(milestones.get(next)) + " FXP.";
        return say(source, "%s · %s · %d × %d blocks · %d FXP earned · %d spendable. %s".formatted(
            progress.stage().name(), settings.difficultyChoice(), progress.width(), progress.depth(),
            progress.earnedXp(), progress.spendableXp(), nextExpansion));
    }

    static boolean canExpand(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_ADMIN)
            || source.getEntity() instanceof ServerPlayer player && source.getServer().isSingleplayerOwner(player.nameAndId());
    }

    private static int expand(CommandSourceStack source, String direction, int preview) throws CommandSyntaxException {
        var frontier = active(source);
        TerritoryBounds.Edge edge;
        try {
            edge = TerritoryBounds.Edge.valueOf(direction.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ERROR.create("Choose north, east, south, or west.");
        }
        try {
            frontier.expand(edge, preview);
            return 1;
        } catch (IOException | IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int claim(CommandSourceStack source, ChunkCell cell, long quotedCost) throws CommandSyntaxException {
        try {
            active(source).claim(cell, quotedCost, source.getEntity() instanceof ServerPlayer player ? player : null);
            return 1;
        } catch (IOException | IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int purchaseUpgrade(CommandSourceStack source, String id, long quotedCost) throws CommandSyntaxException {
        try {
            active(source).purchaseUpgrade(id, quotedCost, source.getEntity() instanceof ServerPlayer player ? player : null);
            return 1;
        } catch (IOException | IllegalStateException | CommandSyntaxException e) {
            if (source.getEntity() instanceof ServerPlayer player) {
                var detail = e instanceof IOException ? Component.translatable("frontierunbound.nexus.save_failed")
                    : Component.literal(e.getMessage());
                player.sendOverlayMessage(FrontierNotice.message(
                    Component.translatable("frontierunbound.nexus.purchase_failed"), detail));
                return 0;
            }
            throw ERROR.create(e.getMessage());
        }
    }

    private static int help(CommandSourceStack source) {
        say(source, "/frontier stats, /frontier border, /frontier level, /frontier leaderboard");
        say(source, "/frontier siege status, join, leave");
        say(source, "/frontier guardian status, join, leave");
        say(source, "/frontier team status, leaderboard, create, invite, accept, leave, kick, transfer");
        say(source, "/frontier individual status");
        say(source, "/frontier competitive status, leaderboard");
        say(source, "/frontier hybrid status, claim <reward>");
        say(source, "/frontier prestige status, claim");
        if (canExpand(source)) {
            say(source, "/frontier siege open, start, stop");
            say(source, "/frontier guardian open, start, stop");
            say(source, "/frontier team enable confirm, disable");
            say(source, "/frontier individual enable confirm, disable");
            say(source, "/frontier competitive enable <players|teams> confirm, disable");
            say(source, "/frontier hybrid enable confirm, disable");
        }
        if (source.permissions().hasPermission(Permissions.COMMANDS_ADMIN)) {
            say(source, "/frontier admin activate, validate, debug, rewards, backup, export, addxp, difficulty");
        }
        return 1;
    }

    private static int leaderboard(CommandSourceStack source) throws CommandSyntaxException {
        var contributions = active(source).progress().contributions();
        if (contributions.isEmpty()) {
            return say(source, "No Frontier contributions yet.");
        }
        contributions.entrySet().stream()
            .sorted(java.util.Map.Entry.<java.util.UUID, Long>comparingByValue().reversed()
                .thenComparing(java.util.Map.Entry.comparingByKey()))
            .limit(10).forEach(entry -> {
                var player = source.getServer().getPlayerList().getPlayer(entry.getKey());
                String name = player == null ? entry.getKey().toString() : player.getScoreboardName();
                say(source, name + " · " + entry.getValue() + " FXP");
            });
        return 1;
    }

    private static int activate(CommandSourceStack source) throws CommandSyntaxException {
        try {
            session(source).activate(true);
            source.sendSuccess(() -> Component.literal("Frontier progression activated."), true);
            return 1;
        } catch (IOException | IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int validate(CommandSourceStack source) throws CommandSyntaxException {
        try {
            var datapacks = FrontierDatapackSettings.load(source.getServer().getResourceManager());
            var campaign = datapacks.campaign();
            var settings = datapacks.apply(FrontierServer.readSettings(), source.getServer());
            String pack = campaign.source() == null ? "" : " Campaign from " + campaign.source() + ".";
            String upgrades = datapacks.upgradeCount() == 0 ? "" : " Datapack upgrades: " + datapacks.upgradeCount() + ".";
            String challenges = datapacks.challengeCount() == 0 ? "" : " Datapack challenges: " + datapacks.challengeCount() + ".";
            String dimensions = datapacks.dimensionCount() == 0 ? "" : " Datapack dimension rules: " + datapacks.dimensionCount() + ".";
            int advancementRewards = datapacks.advancementRewardIds().size();
            String advancements = advancementRewards == 0 ? "" : " Datapack advancement rewards: " + advancementRewards + ".";
            String difficulties = datapacks.difficultyCount() == 0 ? "" : " Datapack difficulty presets: " + datapacks.difficultyCount() + ".";
            return say(source, "Frontier settings are valid. " + settings.milestones().size()
                + " milestones, " + settings.rewards().size() + " reward rules." + pack + upgrades + challenges + dimensions + advancements + difficulties);
        } catch (IOException e) {
            throw ERROR.create(e.getCause() == null ? e.getMessage() : e.getCause().getMessage());
        }
    }

    private static int debug(CommandSourceStack source) throws CommandSyntaxException {
        var frontier = session(source);
        var progress = frontier.progress();
        var report = new StringBuilder("Frontier diagnostics\n");
        if (progress != null) {
            report.append("World progression · Active\nSaved settings · ").append(debugSettings(progress.settings()));
            if (frontier.saveFailed()) {
                report.append("\nLatest progression write failed. See the server log.");
            }
        } else if (frontier.loadError() != null) {
            report.append("World progression · Unreadable save\n").append(frontier.loadError());
        } else {
            report.append("World progression · Inactive");
        }
        try {
            var settings = frontier.readActivationSettings();
            report.append("\nActivation settings · Valid\nEffective preset · ").append(debugSettings(settings));
        } catch (IOException e) {
            report.append("\nActivation settings · Invalid\n").append(e.getMessage());
        }
        return say(source, report.toString());
    }

    private static String debugSettings(FrontierSettings settings) {
        return "%s difficulty · %s expansion · %s lock".formatted(
            settings.difficultyChoice(), settings.expansionMode(), settings.difficultyLock());
    }

    private static int backup(CommandSourceStack source) throws CommandSyntaxException {
        try {
            return say(source, "Frontier progression backed up to " + active(source).backup());
        } catch (IOException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int export(CommandSourceStack source) throws CommandSyntaxException {
        try {
            return say(source, "Frontier settings exported to " + session(source).writePreset());
        } catch (IOException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static int addXp(CommandSourceStack source, java.util.UUID target, long amount) throws CommandSyntaxException {
        var frontier = active(source);
        long granted = frontier.award(target, amount);
        frontier.flush();
        source.sendSuccess(() -> Component.literal("Granted " + granted + " Frontier XP."), true);
        return granted > 0 ? 1 : 0;
    }

    private static int difficulty(CommandSourceStack source, String preset, boolean confirmed) throws CommandSyntaxException {
        try {
            var frontier = active(source);
            frontier.changeDifficulty(preset, confirmed);
            frontier.flush();
            source.sendSuccess(() -> Component.literal("Frontier difficulty set to " + frontier.progress().settings().difficultyChoice() + "."), true);
            return 1;
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw ERROR.create(e.getMessage());
        }
    }

    private static FrontierServer session(CommandSourceStack source) throws CommandSyntaxException {
        var frontier = FrontierServer.get(source.getServer());
        if (frontier == null) {
            throw ERROR.create("Frontier is still loading.");
        }
        return frontier;
    }

    static FrontierServer active(CommandSourceStack source) throws CommandSyntaxException {
        var frontier = session(source);
        if (frontier.progress() == null) {
            throw ERROR.create(frontier.loadError() == null ? "Frontier progression is inactive." : frontier.loadError());
        }
        return frontier;
    }

    static int say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
