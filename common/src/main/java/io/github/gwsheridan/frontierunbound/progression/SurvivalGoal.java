package io.github.gwsheridan.frontierunbound.progression;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum SurvivalGoal {
    FIRST_VEIN("mining/first_vein"),
    BASE_METALS("mining/base_metals"),
    RARE_FINDS("mining/rare_finds"),
    DEEP_SPECTRUM("mining/deep_spectrum"),
    HANDLE_WITH_CARE("mining/handle_with_care"),
    LUCKY_STRIKE("mining/lucky_strike"),
    HIGHLAND_VEIN("mining/highland_vein"),
    A_COAL_SEAM("mining/a_coal_seam"),
    UNDER_PRESSURE("mining/under_pressure"),
    SUBMERGED_SEAM("mining/submerged_seam"),
    RAIL_MINER("mining/rail_miner"),
    THE_LAST_CHIP("mining/the_last_chip"),
    CRYSTAL_KEEPER("mining/crystal_keeper"),
    FIRST_HARVEST("farming/first_harvest"),
    ROOT_AND_GRAIN("farming/root_and_grain"),
    FULL_BASKET("farming/full_basket"),
    WATER_AT_THE_ROOTS("farming/water_at_the_roots"),
    HEIRLOOM_PLOT("farming/heirloom_plot"),
    BERRY_FORAGER("farming/berry_forager"),
    SOIL_TO_SEEDBED("farming/soil_to_seedbed"),
    CALM_HARVEST("farming/calm_harvest"),
    A_LITTLE_ENCOURAGEMENT("farming/a_little_encouragement"),
    GOURD_HARVEST("farming/gourd_harvest"),
    CUT_AND_COME_AGAIN("farming/cut_and_come_again"),
    BARNYARD_GENERATIONS("farming/barnyard_generations"),
    FUNGAL_GROWER("farming/fungal_grower"),
    HOLD_THE_LINE("combat/hold_the_line"),
    THREE_THREATS("combat/three_threats"),
    COUNTERSHOT("combat/countershot"),
    NIGHT_WATCH("combat/night_watch"),
    CLOSE_QUARTERS("combat/close_quarters"),
    LONG_SHOT("combat/long_shot"),
    SPEARHEAD("combat/spearhead"),
    HAMMERFALL("combat/hammerfall"),
    THIN_MARGIN("combat/thin_margin"),
    BLAST_CONTROL("combat/blast_control"),
    BREATHLESS_DUEL("combat/breathless_duel"),
    SADDLE_LANCE("combat/saddle_lance"),
    ROCKET_FINALE("combat/rocket_finale"),
    A_PLACE_TO_WORK("building/a_place_to_work"),
    FRAMED_AND_GLAZED("building/framed_and_glazed"),
    LIGHTS_ALONG_THE_WAY("building/lights_along_the_way"),
    SPECIALISTS_WORKSHOP("building/specialists_workshop"),
    SIGNAL_WORKS("building/signal_works"),
    FROM_THE_GROUND_UP("building/from_the_ground_up"),
    WORKING_ENTRANCE("building/working_entrance"),
    SMOKE_SIGNAL("building/smoke_signal"),
    TOWN_SQUARE("building/town_square"),
    COPPER_CARE("building/copper_care"),
    HALL_OF_BOOKS("building/hall_of_books"),
    BEACON_BASE("building/beacon_base"),
    BRIDGEWRIGHT("building/bridgewright"),
    WATERLINE_WORKS("building/waterline_works"),
    LIGHT_ON_DEMAND("building/light_on_demand"),
    RAILHEAD("building/railhead"),
    CAST_IN_COLOUR("building/cast_in_colour"),
    LISTENING_ROOM("building/listening_room"),
    FIRST_TRAIL("exploration/first_trail"),
    WATERS_EDGE("exploration/waters_edge"),
    ABOVE_THE_TREE_LINE("exploration/above_the_tree_line"),
    FOREST_CIRCUIT("exploration/forest_circuit"),
    BELOW_THE_SURFACE("exploration/below_the_surface"),
    BLUEWATER_VOYAGE("exploration/bluewater_voyage"),
    DRYLANDS_ROUTE("exploration/drylands_route"),
    TRAIL_RIDER("exploration/trail_rider"),
    HIGH_FLIGHT("exploration/high_flight"),
    CANOPY_WALK("exploration/canopy_walk"),
    REEF_DIVER("exploration/reef_diver"),
    CAVE_SURVEY("exploration/cave_survey"),
    ICE_LANE("exploration/ice_lane"),
    POWDER_TREK("exploration/powder_trek"),
    PETALS_AND_PALE_OAKS("exploration/petals_and_pale_oaks"),
    VILLAGE_VISITOR("exploration/village_visitor"),
    LAYERS_OF_HISTORY("exploration/layers_of_history"),
    PEARL_TRAVERSE("exploration/pearl_traverse"),
    STONEBOUND("nexus/stonebound"),
    SURVEYORS_LENS("nexus/surveyors_lens"),
    AMETHYST_ATTUNEMENT("nexus/amethyst_attunement"),
    TIMEWORN_HEART("nexus/timeworn_heart"),
    NEXUS_NETWORK("nexus/nexus_network"),
    OUTPOST_NEXUS("nexus/outpost_nexus"),
    NEXUS_WORKSHOP("nexus/nexus_workshop"),
    NEXUS_SALVAGER("nexus/nexus_salvager"),
    FORTUNE_IN_ACTION("nexus/fortune_in_action"),
    THREE_TRADES("nexus/three_trades"),
    WARD_AT_WORK("nexus/ward_at_work"),
    HASTENED_ACCESS("nexus/hastened_access"),
    EMBER_CROSSING("dimensions/ember_crossing"),
    THE_FAR_SHORE("dimensions/the_far_shore"),
    NETHER_FIELD_NOTES("dimensions/nether_field_notes"),
    END_CARTOGRAPHER("dimensions/end_cartographer"),
    EMBERS_IN_THE_ROCK("dimensions/embers_in_the_rock"),
    LAVA_FERRYMAN("dimensions/lava_ferryman"),
    ANCHOR_POINT("dimensions/anchor_point"),
    SOUL_RUNNER("dimensions/soul_runner"),
    SHELLBREAKER("dimensions/shellbreaker"),
    CHORUS_GARDENER("dimensions/chorus_gardener"),
    OUTER_ISLANDS("dimensions/outer_islands"),
    A_FIXED_POINT("dimensions/a_fixed_point"),
    VOID_GLIDE("dimensions/void_glide"),
    GOLDEN_OFFERING("dimensions/golden_offering"),
    BORROWED_FIRE("dimensions/borrowed_fire"),
    DRAGONS_DRAUGHT("dimensions/dragons_draught"),
    SAFE_PASSAGE("dimensions/safe_passage");

    private static final Set<String> IDS = Arrays.stream(values())
        .map(goal -> "frontierunbound:" + goal.path()).collect(Collectors.toUnmodifiableSet());
    private final String path;

    SurvivalGoal(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static boolean includes(String id) {
        return IDS.contains(id);
    }
}
