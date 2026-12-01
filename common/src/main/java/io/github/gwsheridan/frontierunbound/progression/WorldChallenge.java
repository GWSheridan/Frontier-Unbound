package io.github.gwsheridan.frontierunbound.progression;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public enum WorldChallenge {
    ORES("miners_fortune", 24, 60),
    CROPS("bountiful_harvest", 32, 45),
    BREEDING("growing_herd", 8, 50),
    HOSTILES("frontier_defender", 12, 70),
    BIOMES("overworld_scout", 4, 100),
    FISH("rivers_bounty", 16, 70),
    WORKSHOPS("workshop_circuit", 6, 80),
    WOOL("wool_stockpile", 16, 50),
    RELICS("trailside_relics", 8, 90),
    NETHER_ORES("nether_delver", 24, 120),
    IRONWORKS("ironworks", 32, 80),
    SHIELD_LINE("shield_line", 16, 70),
    WAYSTONES("waystone_network", 4, 130),
    PIGLIN_OFFERS("gilded_exchange", 12, 90),
    END_SHULKERS("end_city_sweep", 8, 150),
    HONEY("apiary_rounds", 12, 75),
    RAIL_CHUNKS("track_layers", 8, 100),
    PEARL_TRAVEL("pearl_relay", 6, 110),
    NETHER_WART("nether_wart_harvest", 24, 90),
    WITHER("wither_watch", 1, 300),
    COMPOST("compost_crew", 16, 60),
    LAMPS("lamp_network", 6, 105),
    WOLF_PATROL("pack_patrol", 12, 95),
    ANCHORS("anchor_stations", 4, 135),
    BREATH("breath_reserve", 6, 160),
    BERRIES("berry_baskets", 24, 75),
    BRIDGES("bridge_crew", 4, 120),
    TOTEMS("last_chance", 3, 145),
    GHAST_RETURNS("ghast_rebound", 4, 160),
    END_CARGO("end_cargo", 6, 155),
    MILK("dairy_rounds", 16, 65),
    YOUNG_STOCK("nursery_crew", 20, 85),
    CRITICALS("critical_line", 12, 110),
    FUNGI("nether_canopies", 6, 145),
    END_LIGHTS("end_trail_lights", 4, 135),
    COCOA("cocoa_stores", 24, 80),
    COPPER_SEAL("copper_seal", 6, 120),
    RAIL_EXCURSIONS("rail_excursions", 6, 115),
    GLOWSTONE("glowstone_reserve", 24, 145),
    CHORUS("chorus_crossing", 6, 155),
    CLAY("clay_stockpile", 24, 100),
    DRY_DOCKS("dry_docks", 4, 120),
    ANTIDOTE("antidote_run", 8, 95),
    LAVA_CROSSINGS("lava_crossings", 6, 145),
    SHELL_GUARD("shell_guard", 8, 160),
    GOURD_BASKETS("gourd_baskets", 24, 85),
    SIGNAL_FIRES("signal_fires", 4, 125),
    COUNTERSHOT_CREW("countershot_crew", 12, 115),
    BASTION_BREAKERS("bastion_breakers", 8, 155),
    VOID_SURVEY("void_survey", 6, 175);

    public static final List<WorldChallenge> CATALOG = List.of(values());
    public static final List<String> WORKSTATION_IDS = List.of(
        "minecraft:crafting_table", "minecraft:furnace", "minecraft:chest",
        "minecraft:stonecutter", "minecraft:smithing_table", "minecraft:grindstone");
    private final String id;
    private final Rule defaults;

    WorldChallenge(String id, int target, int xp) {
        this.id = id;
        defaults = new Rule(target, xp);
    }

    public String id() {
        return id;
    }

    public Rule rule(FrontierSettings settings) {
        return settings.worldChallenges().get(id);
    }

    static Map<String, Rule> validated(Map<String, Rule> overrides) {
        var rules = new LinkedHashMap<String, Rule>();
        for (var challenge : CATALOG) {
            rules.put(challenge.id, challenge.defaults);
        }
        if (overrides != null) {
            if (!rules.keySet().containsAll(overrides.keySet())) {
                throw new IllegalArgumentException("Unknown Frontier world challenge ID");
            }
            rules.putAll(overrides);
        }
        if (rules.get(WORKSHOPS.id).target() > WORKSTATION_IDS.size()) {
            throw new IllegalArgumentException("Workshop Circuit cannot require more than six workstation types");
        }
        return Map.copyOf(rules);
    }

    public record Rule(int target, int xp) {
        public static final int MAX_VALUE = 1_000_000;

        public Rule {
            if (target < 0 || target > MAX_VALUE || xp < 0 || xp > MAX_VALUE) {
                throw new IllegalArgumentException("Invalid Frontier world challenge target or reward");
            }
        }
    }

    public record Status(WorldChallenge challenge, int count, Rule rule) {
        public Status {
            if (rule.target() == 0 || count < 0 || count > rule.target()) {
                throw new IllegalArgumentException("Invalid Frontier world challenge status");
            }
        }

        public boolean complete() {
            return count == rule.target();
        }
    }
}
