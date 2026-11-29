package io.github.gwsheridan.frontierunbound.progression;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class CompetitiveProgress {
    public static final int MAX_ROWS = 10;
    public static final int MAX_NAME = 20;

    private final Format format;
    private final Map<String, Entry> playerScores;
    private final Map<String, Entry> teamScores;
    private transient Board board;
    private transient int worldWidth;
    private transient TerritoryBounds worldBounds;

    public CompetitiveProgress() {
        this(null, Map.of(), Map.of());
    }

    private CompetitiveProgress(Format format, Map<String, Entry> players, Map<String, Entry> teams) {
        this.format = format;
        playerScores = new HashMap<>(Map.copyOf(players));
        teamScores = new HashMap<>(Map.copyOf(teams));
    }

    CompetitiveProgress copy() {
        return withFormat(format);
    }

    CompetitiveProgress withFormat(Format selected) {
        return new CompetitiveProgress(selected, playerScores, teamScores);
    }

    public Format format() {
        return format;
    }

    public boolean enabled() {
        return format != null;
    }

    void validate(FrontierSettings settings, Map<UUID, Long> contributions, TeamLedger teams, long worldEarned) {
        playerScores.forEach((id, entry) -> {
            if (entry.milestone() >= settings.milestones().size()
                || entry.earned() > contributions.getOrDefault(UUID.fromString(id), 0L)) {
                throw new IllegalArgumentException("Invalid Frontier player race score");
            }
        });
        long teamTotal = 0;
        for (var score : teamScores.entrySet()) {
            var entry = score.getValue();
            if (teams.team(score.getKey()) == null || !score.getKey().equals(entry.name())
                || entry.milestone() >= settings.milestones().size() || entry.earned() > worldEarned - teamTotal) {
                throw new IllegalArgumentException("Invalid Frontier team race score");
            }
            teamTotal += entry.earned();
        }
    }

    public boolean recordPlayer(UUID player, String name, boolean eligible) {
        String id = player.toString();
        var before = playerScores.get(id);
        if (before == null ? format != Format.PLAYERS || !eligible : before.name().equals(name)) {
            return false;
        }
        playerScores.put(id, before == null ? new Entry(name, 0, 0) : new Entry(name, before.earned(), before.milestone()));
        board = null;
        return true;
    }

    void credit(UUID player, long amount, TeamLedger teams, FrontierSettings settings) {
        if (!enabled()) {
            return;
        }
        String id = entrant(player, teams);
        if (id == null) {
            return;
        }
        var scores = scores();
        var previous = scores.get(id);
        String name = previous != null ? previous.name() : format == Format.TEAMS ? id : id.substring(0, 8);
        long earned = (previous == null ? 0 : previous.earned()) + amount;
        int milestone = settings.reachMilestone(previous == null ? 0 : previous.milestone(), earned);
        scores.put(id, new Entry(name, earned, milestone));
        board = null;
    }

    void updateDifficulty(FrontierSettings settings) {
        if (enabled()) {
            scores().replaceAll((id, entry) -> new Entry(entry.name(), entry.earned(),
                settings.reachMilestone(entry.milestone(), entry.earned())));
            board = null;
        }
    }

    int reach(UUID player, TeamLedger teams, FrontierSettings settings) {
        return reach(scores().get(entrant(player, teams)), settings);
    }

    public View view(UUID player, WorldProgress world) {
        if (!enabled()) {
            return null;
        }
        String id = entrant(player, world.teams());
        var entry = scores().get(id);
        var ranked = board(world);
        int reach = reach(entry, world.settings());
        var next = world.settings().nextReachMilestone(entry == null ? 0 : entry.milestone());
        return new View(format, id == null ? "" : entry == null ? (format == Format.TEAMS ? id : "") : entry.name(),
            reach, area(ranked.areas(), reach, world), entry == null ? 0 : entry.earned(),
            id == null ? 0 : ranked.ranks().getOrDefault(id, 0),
            next == null ? 0 : world.settings().requirement(next), ranked.leaders());
    }

    public List<Standing> leaders(WorldProgress world) {
        return enabled() ? board(world).leaders() : List.of();
    }

    private Board board(WorldProgress world) {
        if (board != null && worldWidth == world.width() && Objects.equals(worldBounds, world.bounds())) {
            return board;
        }

        Map<Integer, Long> areas = new HashMap<>();
        var ordered = scores().entrySet().stream().map(row -> {
            var entry = row.getValue();
            return new Candidate(row.getKey(), entry.name(), area(areas, reach(entry, world.settings()), world), entry.earned());
        }).sorted(Comparator.comparingLong(Candidate::area).reversed()
            .thenComparing(Candidate::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Candidate::id)).toList();
        Map<String, Integer> ranks = new HashMap<>();
        var leaders = new ArrayList<Standing>(Math.min(MAX_ROWS, ordered.size()));
        int rank = 0;
        long last = -1;
        for (int i = 0; i < ordered.size(); i++) {
            var entry = ordered.get(i);
            if (entry.area() != last) {
                rank = i + 1;
                last = entry.area();
            }
            ranks.put(entry.id(), rank);
            if (i < MAX_ROWS) {
                leaders.add(new Standing(rank, entry.name(), entry.area(), entry.earned()));
            }
        }
        worldWidth = world.width();
        worldBounds = world.bounds();
        board = new Board(ranks, List.copyOf(leaders), areas);
        return board;
    }

    private static long area(Map<Integer, Long> areas, int width, WorldProgress world) {
        return areas.computeIfAbsent(width, world::reachableArea);
    }

    private static int reach(Entry entry, FrontierSettings settings) {
        return settings.width(settings.milestones().get(entry == null ? 0 : entry.milestone()));
    }

    private String entrant(UUID player, TeamLedger teams) {
        return format == Format.TEAMS ? teams.membership(player) : player.toString();
    }

    private Map<String, Entry> scores() {
        return format == Format.TEAMS ? teamScores : playerScores;
    }

    public enum Format {
        PLAYERS, TEAMS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private record Entry(String name, long earned, int milestone) {
        Entry {
            if (name.isBlank() || name.length() > MAX_NAME || earned < 0 || milestone < 0 || earned == 0 && milestone != 0) {
                throw new IllegalArgumentException("Invalid Frontier race entry");
            }
        }
    }

    private record Candidate(String id, String name, long area, long earned) {
    }

    private record Board(Map<String, Integer> ranks, List<Standing> leaders, Map<Integer, Long> areas) {
    }

    public record View(Format format, String entrant, int reach, long area, long earned, int rank, long nextXp,
                       List<Standing> leaders) {
    }

    public record Standing(int rank, String name, long area, long earned) {
    }
}
