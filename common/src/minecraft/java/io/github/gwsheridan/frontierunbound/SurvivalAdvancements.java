package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.progression.SurvivalGoal;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

final class SurvivalAdvancements {
    private static final TagKey<Block> DIAMOND_ORES = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("diamond_ores"));
    private static final TagKey<Block> EMERALD_ORES = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("emerald_ores"));
    private static final TagKey<Block> COAL_ORES = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("coal_ores"));

    private SurvivalAdvancements() {}

    static void mined(ServerPlayer player, BlockPos pos, FrontierServer.MiningSnapshot snapshot) {
        var state = snapshot.state();
        if (snapshot.pickaxe()) {
            if (state.is(Blocks.STONE)) {
                grant(player, SurvivalGoal.ACROSS_THE_STRATA, "stone");
            } else if (state.is(Blocks.DEEPSLATE)) {
                grant(player, SurvivalGoal.ACROSS_THE_STRATA, "deepslate");
            }
        }
        if (!state.is(BlockTags.ORES)) {
            return;
        }
        grant(player, SurvivalGoal.FIRST_VEIN, "ore");
        var level = player.level();
        var miner = player.blockPosition();
        var haste = player.getEffect(MobEffects.HASTE);
        if (haste != null && haste.getAmplifier() >= 1) {
            grant(player, SurvivalGoal.HASTE_AT_THE_FACE, "hastened_ore");
        }
        if (state.is(BlockTags.COPPER_ORES) && pos.getY() < 0 && level.getBiome(pos).is(Biomes.DRIPSTONE_CAVES)) {
            grant(player, SurvivalGoal.CAVE_SAMPLE, "dripstone_copper");
        }
        if (!level.canSeeSky(miner) && level.getBrightness(LightLayer.BLOCK, miner) == 0) {
            grant(player, SurvivalGoal.DARK_SEAM, "dark_ore");
        }
        if (snapshot.pickaxe() && snapshot.lastDurability() && player.getMainHandItem().isEmpty()) {
            grant(player, SurvivalGoal.THE_LAST_CHIP, "pickaxe_broke");
        }
        if (player.isUnderWater()) {
            grant(player, SurvivalGoal.SUBMERGED_SEAM, "submerged_ore");
        }
        boolean ridingMinecart = player.getVehicle() instanceof AbstractMinecart;
        if (state.is(BlockTags.COPPER_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "copper");
        }
        if (state.is(BlockTags.IRON_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "iron");
            if (ridingMinecart) {
                grant(player, SurvivalGoal.RAIL_MINER, "iron");
            }
        }
        if (state.is(BlockTags.GOLD_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "gold");
            if (ridingMinecart) {
                grant(player, SurvivalGoal.RAIL_MINER, "gold");
            }
        }
        boolean diamond = state.is(DIAMOND_ORES);
        boolean emerald = state.is(EMERALD_ORES);
        if (diamond) {
            grant(player, SurvivalGoal.RARE_FINDS, "diamond");
            if (snapshot.silkTouch()) {
                grant(player, SurvivalGoal.HANDLE_WITH_CARE, "diamond");
            }
        }
        if (emerald) {
            grant(player, SurvivalGoal.RARE_FINDS, "emerald");
            if (pos.getY() >= 96) {
                grant(player, SurvivalGoal.HIGHLAND_VEIN, "emerald");
            }
        }
        if ((diamond || emerald) && snapshot.fortune() >= 3) {
            grant(player, SurvivalGoal.LUCKY_STRIKE, "fortune");
        }
        if (state.is(Blocks.DEEPSLATE_REDSTONE_ORE)) {
            grant(player, SurvivalGoal.DEEP_SPECTRUM, "redstone");
        } else if (state.is(Blocks.DEEPSLATE_LAPIS_ORE)) {
            grant(player, SurvivalGoal.DEEP_SPECTRUM, "lapis");
        }
        if ((state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE))
            && state.getValue(BlockStateProperties.LIT)) {
            grant(player, SurvivalGoal.LIVE_WIRE, state.is(Blocks.REDSTONE_ORE) ? "redstone" : "deepslate_redstone");
        }
        if (state.is(COAL_ORES)) {
            awardNextCriterion(player, SurvivalGoal.A_COAL_SEAM, "ore_");
        }
        if (state.is(Blocks.DEEPSLATE_DIAMOND_ORE) && pos.getY() <= -48) {
            grant(player, SurvivalGoal.UNDER_PRESSURE, "deep_diamond");
        }
    }

    static void minedNether(ServerPlayer player, BlockState state) {
        if (state.is(Blocks.NETHER_QUARTZ_ORE)) {
            grant(player, SurvivalGoal.EMBERS_IN_THE_ROCK, "quartz");
        } else if (state.is(Blocks.ANCIENT_DEBRIS)) {
            grant(player, SurvivalGoal.EMBERS_IN_THE_ROCK, "ancient_debris");
        }
    }

    static void minedCrystal(ServerPlayer player, BlockPos pos, FrontierServer.MiningSnapshot snapshot) {
        var state = snapshot.state();
        if (snapshot.correctTool() && snapshot.pickaxe() && state.is(Blocks.AMETHYST_CLUSTER)) {
            var support = pos.relative(state.getValue(AmethystClusterBlock.FACING).getOpposite());
            if (player.level().getBlockState(support).is(Blocks.BUDDING_AMETHYST)) {
                grant(player, SurvivalGoal.CRYSTAL_KEEPER, "budding_cluster");
            }
        }
    }

    static void minedNexus(ServerPlayer player, NexusBlock nexus) {
        if (nexus.tier().supports(NexusTier.ENCHANTED)) {
            grant(player, SurvivalGoal.NEXUS_SALVAGER, "recovered_nexus");
        }
    }

    static void minedShrieker(ServerPlayer player, FrontierServer.MiningSnapshot snapshot) {
        var state = snapshot.state();
        if (state.is(Blocks.SCULK_SHRIEKER) && state.getValue(SculkShriekerBlock.CAN_SUMMON)
            && snapshot.correctTool() && snapshot.silkTouch()) {
            grant(player, SurvivalGoal.SILENT_RECOVERY, "shrieker");
        }
    }

    static void minedClay(ServerPlayer player, FrontierServer.MiningSnapshot snapshot) {
        if (snapshot.state().is(Blocks.CLAY) && snapshot.correctTool()) {
            grant(player, SurvivalGoal.CLAY_SPLIT, snapshot.silkTouch() ? "clay_block" : "clay_balls");
        }
    }

    static void collectedMaterials(ServerPlayer player, FrontierServer.MiningSnapshot snapshot) {
        if (!snapshot.correctTool()) {
            return;
        }
        var state = snapshot.state();
        if (snapshot.pickaxe()) {
            if (state.is(Blocks.CALCITE)) {
                grant(player, SurvivalGoal.GEODE_SHELL, "calcite");
            } else if (state.is(Blocks.SMOOTH_BASALT)) {
                grant(player, SurvivalGoal.GEODE_SHELL, "smooth_basalt");
            } else if (snapshot.silkTouch() && state.is(Blocks.PACKED_ICE)) {
                grant(player, SurvivalGoal.ICE_QUARRY, "packed_ice");
            } else if (snapshot.silkTouch() && state.is(Blocks.BLUE_ICE)) {
                grant(player, SurvivalGoal.ICE_QUARRY, "blue_ice");
            }
        }
        if (snapshot.shovel() && state.is(Blocks.GRAVEL) && snapshot.fortune() >= 3 && !snapshot.silkTouch()) {
            grant(player, SurvivalGoal.FLINT_FINDER, "fortune_gravel");
        }
        if (snapshot.silkTouch() && state.is(Blocks.SEA_LANTERN) && player.isUnderWater()) {
            grant(player, SurvivalGoal.LANTERN_DIVER, "underwater_lantern");
        }
        if (snapshot.silkTouch() && snapshot.occupiedHive()) {
            grant(player, SurvivalGoal.HIVE_ON_THE_MOVE, "occupied_hive");
        }
    }

    static void minedObsidian(ServerPlayer player, FrontierServer.MiningSnapshot snapshot) {
        if (!snapshot.correctTool() || !snapshot.pickaxe()) {
            return;
        }
        if (snapshot.state().is(Blocks.OBSIDIAN)) {
            grant(player, SurvivalGoal.OBSIDIAN_PAIR, "obsidian");
        } else if (snapshot.state().is(Blocks.CRYING_OBSIDIAN)) {
            grant(player, SurvivalGoal.OBSIDIAN_PAIR, "crying_obsidian");
        }
    }

    static void usedNether(ServerPlayer player, FrontierServer.BlockUseSnapshot snapshot, BlockState after) {
        var before = snapshot.state();
        if (snapshot.item() == Items.GLOWSTONE && before.is(Blocks.RESPAWN_ANCHOR) && after.is(Blocks.RESPAWN_ANCHOR)
            && before.getValue(RespawnAnchorBlock.CHARGE) < RespawnAnchorBlock.MAX_CHARGES
            && after.getValue(RespawnAnchorBlock.CHARGE) == RespawnAnchorBlock.MAX_CHARGES) {
            grant(player, SurvivalGoal.ANCHOR_POINT, "fully_charged");
        }
        if (snapshot.item() == Items.BONE_MEAL) {
            if (before.is(Blocks.CRIMSON_FUNGUS) && after.is(Blocks.CRIMSON_STEM)) {
                grant(player, SurvivalGoal.NETHER_CANOPY, "crimson");
            } else if (before.is(Blocks.WARPED_FUNGUS) && after.is(Blocks.WARPED_STEM)) {
                grant(player, SurvivalGoal.NETHER_CANOPY, "warped");
            }
        }
    }

    static boolean calmHoneyHarvest(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        return before.getBlock() instanceof BeehiveBlock && after.is(before.getBlock())
            && before.getValue(BeehiveBlock.HONEY_LEVEL) == BeehiveBlock.MAX_HONEY_LEVELS
            && after.getValue(BeehiveBlock.HONEY_LEVEL) == 0 && CampfireBlock.isSmokeyPos(level, pos);
    }

    static void used(ServerPlayer player, BlockPos pos, FrontierServer.BlockUseSnapshot snapshot, BlockState after,
                     boolean calmHoneyHarvest) {
        var before = snapshot.state();
        var level = player.level();
        if (before.is(Blocks.CHISELED_BOOKSHELF) && after.is(Blocks.CHISELED_BOOKSHELF)
            && ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.stream().anyMatch(slot -> !before.getValue(slot) && after.getValue(slot))
            && hasShelfComparator(level, pos)) {
            grant(player, SurvivalGoal.LIBRARY_SIGNAL, "book_inserted");
        }
        if (before.getBlock() instanceof TrapDoorBlock && !before.getValue(TrapDoorBlock.OPEN)
            && hasLadderHatch(level, pos, after)) {
            grant(player, SurvivalGoal.HATCHWAY, "open_hatch");
        }
        if (before.is(Blocks.FLOWER_POT) && after.getBlock() instanceof FlowerPotBlock pot) {
            var plant = pot.getPotted();
            if (plant == Blocks.FERN) {
                grant(player, SurvivalGoal.WINDOWSILL_GARDEN, "fern");
            } else if (plant.defaultBlockState().is(BlockTags.SMALL_FLOWERS)) {
                grant(player, SurvivalGoal.WINDOWSILL_GARDEN, "flower");
            }
        }
        if (before.is(Blocks.COMPOSTER) && before.getValue(ComposterBlock.LEVEL) == ComposterBlock.READY
            && after.is(Blocks.COMPOSTER) && after.getValue(ComposterBlock.LEVEL) == ComposterBlock.MIN_LEVEL) {
            grant(player, SurvivalGoal.COMPOST_CYCLE, "bone_meal");
        }
        if (before.is(Blocks.JUKEBOX) && !before.getValue(JukeboxBlock.HAS_RECORD)
            && after.is(Blocks.JUKEBOX) && after.getValue(JukeboxBlock.HAS_RECORD)
            && level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox && jukebox.getSongPlayer().isPlaying()) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var neighbor = pos.relative(direction);
                if (level.getWorldBorder().isWithinBounds(neighbor) && level.getBlockState(neighbor).is(Blocks.NOTE_BLOCK)) {
                    grant(player, SurvivalGoal.LISTENING_ROOM, "disc_playing");
                    break;
                }
            }
        }
        var unlitLamp = snapshot.unlitLamp();
        if (unlitLamp != null && after.is(Blocks.LEVER) && after.getValue(BlockStateProperties.POWERED)
            && player.level().getWorldBorder().isWithinBounds(unlitLamp)) {
            var lamp = player.level().getBlockState(unlitLamp);
            if (lamp.is(Blocks.REDSTONE_LAMP) && lamp.getValue(BlockStateProperties.LIT)) {
                grant(player, SurvivalGoal.LIGHT_ON_DEMAND, "switched_on");
            }
        }
        if (snapshot.item() == Items.BONE_MEAL && after.is(Blocks.MUSHROOM_STEM)) {
            if (before.is(Blocks.RED_MUSHROOM)) {
                grant(player, SurvivalGoal.FUNGAL_GROWER, "red");
            } else if (before.is(Blocks.BROWN_MUSHROOM)) {
                grant(player, SurvivalGoal.FUNGAL_GROWER, "brown");
            }
        }
        if (snapshot.item() == Items.BONE_MEAL) {
            if (before.is(Blocks.OAK_SAPLING) && after.is(Blocks.OAK_LOG)) {
                grant(player, SurvivalGoal.ORCHARD_PAIR, "oak");
            } else if (before.is(Blocks.BIRCH_SAPLING) && after.is(Blocks.BIRCH_LOG)) {
                grant(player, SurvivalGoal.ORCHARD_PAIR, "birch");
            }
        }
        if (before.is(Blocks.SWEET_BERRY_BUSH) && after.is(Blocks.SWEET_BERRY_BUSH)
            && before.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE
            && after.getValue(SweetBerryBushBlock.AGE) == 1) {
            grant(player, SurvivalGoal.BERRY_FORAGER, "sweet_berries");
        } else if (CaveVines.hasGlowBerries(before) && after.is(before.getBlock()) && !CaveVines.hasGlowBerries(after)) {
            grant(player, SurvivalGoal.BERRY_FORAGER, "glow_berries");
        } else if (snapshot.hoe() && before.is(Blocks.COARSE_DIRT) && after.is(Blocks.DIRT)) {
            grant(player, SurvivalGoal.SOIL_TO_SEEDBED, "coarse_dirt");
        } else if (snapshot.hoe() && before.is(Blocks.DIRT) && after.is(Blocks.FARMLAND)) {
            grant(player, SurvivalGoal.SOIL_TO_SEEDBED, "farmland");
        } else if (before.is(Blocks.COPPER_BLOCK.weathering().exposed()) && after.is(Blocks.COPPER_BLOCK.weathering().unaffected())
            && snapshot.item().builtInRegistryHolder().is(ItemTags.AXES)) {
            grant(player, SurvivalGoal.COPPER_CARE, "scraped_copper");
        } else if (before.is(Blocks.COPPER_BLOCK.weathering().oxidized()) && after.is(Blocks.COPPER_BLOCK.waxed().oxidized())
            && snapshot.item() == Items.HONEYCOMB) {
            grant(player, SurvivalGoal.COPPER_CARE, "waxed_copper");
        } else if (snapshot.item() == Items.BONE_MEAL && before.getBlock() instanceof CropBlock crop
            && after.is(before.getBlock()) && !crop.isMaxAge(before) && crop.isMaxAge(after)) {
            grant(player, SurvivalGoal.A_LITTLE_ENCOURAGEMENT, "ripe_crop");
        } else if (calmHoneyHarvest) {
            if (snapshot.item() == Items.SHEARS) {
                grant(player, SurvivalGoal.CALM_HARVEST, "honeycomb");
            } else if (snapshot.item() == Items.GLASS_BOTTLE) {
                grant(player, SurvivalGoal.CALM_HARVEST, "honey_bottle");
            }
        }
    }

    static void harvested(ServerPlayer player, BlockPos pos, BlockState state) {
        var soil = player.level().getBlockState(pos.below());
        if (soil.is(Blocks.FARMLAND) && soil.getValue(FarmlandBlock.MOISTURE) == FarmlandBlock.MAX_MOISTURE) {
            grant(player, SurvivalGoal.WATER_AT_THE_ROOTS, "hydrated_crop");
        }
        for (int height = 1; height <= 4; height++) {
            var cover = player.level().getBlockState(pos.above(height));
            if (!cover.isAir()) {
                if (height >= 2 && cover.is(Blocks.GLASS)) {
                    grant(player, SurvivalGoal.UNDER_GLASS, "glass_roof");
                }
                break;
            }
        }
        grant(player, SurvivalGoal.FIRST_HARVEST, "crop");
        var plant = state.getBlock();
        if (plant == Blocks.WHEAT) {
            grant(player, SurvivalGoal.ROOT_AND_GRAIN, "wheat");
        } else if (plant == Blocks.CARROTS) {
            grant(player, SurvivalGoal.ROOT_AND_GRAIN, "carrot");
        } else if (plant == Blocks.POTATOES) {
            grant(player, SurvivalGoal.ROOT_AND_GRAIN, "potato");
        } else if (plant == Blocks.BEETROOTS) {
            grant(player, SurvivalGoal.ROOT_AND_GRAIN, "beetroot");
        }
        awardNextCriterion(player, SurvivalGoal.FULL_BASKET, "crop_");
    }

    static void harvestedProduce(ServerPlayer player, BlockPos pos, FrontierServer.MiningSnapshot snapshot) {
        var state = snapshot.state();
        if (snapshot.attachedGourd()) {
            grant(player, SurvivalGoal.GOURD_HARVEST, state.is(Blocks.MELON) ? "melon" : "pumpkin");
        } else if (state.is(Blocks.SUGAR_CANE) || state.is(Blocks.BAMBOO)) {
            var stalk = state.getBlock();
            if (player.level().getBlockState(pos.below()).is(stalk)) {
                grant(player, SurvivalGoal.CUT_AND_COME_AGAIN, state.is(Blocks.SUGAR_CANE) ? "sugar_cane" : "bamboo");
            }
        } else if (state.is(Blocks.COCOA) && state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE) {
            grant(player, SurvivalGoal.SPECIALTY_HARVEST, "cocoa");
        } else if (state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) {
            grant(player, SurvivalGoal.SPECIALTY_HARVEST, "nether_wart");
        }
    }

    static void bred(ServerPlayer player, EntityType<?> type) {
        if (type == EntityTypes.COW) {
            grant(player, SurvivalGoal.BARNYARD_GENERATIONS, "cow");
        } else if (type == EntityTypes.PIG) {
            grant(player, SurvivalGoal.BARNYARD_GENERATIONS, "pig");
        }
    }

    private static void awardNextCriterion(ServerPlayer player, SurvivalGoal goal, String prefix) {
        var advancement = find(player, goal);
        if (advancement == null) {
            return;
        }
        var progress = player.getAdvancements().getOrStartProgress(advancement);
        if (!progress.isDone()) {
            for (String criterion : progress.getRemainingCriteria()) {
                if (criterion.startsWith(prefix)) {
                    player.getAdvancements().award(advancement, criterion);
                    break;
                }
            }
        }
    }

    static void killed(ServerPlayer player, LivingEntity entity, DamageSource source) {
        grant(player, SurvivalGoal.HOLD_THE_LINE, "hostile");
        var level = player.level();
        long daytime = Math.floorMod(level.getOverworldClockTime(), 24_000L);
        if (daytime >= 13_000 && daytime < 23_000 && level.canSeeSky(entity.blockPosition())) {
            grant(player, SurvivalGoal.NIGHT_WATCH, "night_kill");
        }
        var direct = source.getDirectEntity();
        if (entity.getType() == EntityTypes.ZOMBIE && entity.isOnFire() && daytime < 12_000 && level.canSeeSky(entity.blockPosition())) {
            grant(player, SurvivalGoal.DAYBREAK_DUEL, "burning_zombie");
        }
        if (direct == player && source.is(DamageTypes.PLAYER_ATTACK)
            && player.getItemBySlot(EquipmentSlot.HEAD).is(ItemTags.HEAD_ARMOR)
            && player.getItemBySlot(EquipmentSlot.CHEST).is(ItemTags.CHEST_ARMOR)
            && player.getItemBySlot(EquipmentSlot.LEGS).is(ItemTags.LEG_ARMOR)
            && player.getItemBySlot(EquipmentSlot.FEET).is(ItemTags.FOOT_ARMOR)) {
            grant(player, SurvivalGoal.FULL_KIT, "armoured_melee");
        }
        if (direct instanceof FireworkRocketEntity rocket && rocket.isShotAtAngle() && source.is(DamageTypes.FIREWORKS)) {
            grant(player, SurvivalGoal.ROCKET_FINALE, "crossbow_rocket");
        }
        if (direct == player && source.is(DamageTypes.SPEAR) && player.getVehicle() instanceof Horse horse && horse.isTamed()) {
            grant(player, SurvivalGoal.SADDLE_LANCE, "mounted_spear");
        }
        if (direct instanceof PrimedTnt && source.is(DamageTypes.PLAYER_EXPLOSION)) {
            grant(player, SurvivalGoal.BLAST_CONTROL, "tnt");
        }
        boolean maceSmash = direct == player && source.is(DamageTypes.MACE_SMASH);
        if (direct == player && player.isUnderWater()
            && (maceSmash || source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.SPEAR))) {
            grant(player, SurvivalGoal.BREATHLESS_DUEL, "submerged_melee");
        }
        if (maceSmash) {
            grant(player, SurvivalGoal.HAMMERFALL, "smash");
        }
        if (player.isAlive() && player.getHealth() + player.getAbsorptionAmount() <= 4.0F) {
            grant(player, SurvivalGoal.THIN_MARGIN, "low_health");
        }
        boolean arrow = direct instanceof Arrow || direct instanceof SpectralArrow;
        if (arrow && direct instanceof AbstractArrow shot) {
            var weapon = shot.getWeaponItem();
            if (weapon != null && weapon.is(Items.CROSSBOW) && shot.getPierceLevel() > 0) {
                grant(player, SurvivalGoal.PIERCING_SHOT, "piercing_arrow");
            } else if (weapon != null && weapon.is(Items.BOW) && shot.isOnFire()
                && weapon.getEnchantments().entrySet().stream().anyMatch(entry -> entry.getKey().is(Enchantments.FLAME))) {
                grant(player, SurvivalGoal.FLAME_FLETCHER, "flame_arrow");
            }
        }
        if (arrow && player.distanceToSqr(entity) >= 32.0 * 32.0) {
            grant(player, SurvivalGoal.LONG_SHOT, "distant_arrow");
        } else if (direct instanceof ThrownTrident) {
            grant(player, SurvivalGoal.SPEARHEAD, "thrown_trident");
        }
        var type = entity.getType();
        if ((type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) && direct == player && source.is(DamageTypes.PLAYER_ATTACK)
            && player.getMainHandItem().getEnchantments().entrySet().stream()
                .anyMatch(enchantment -> enchantment.getKey().is(Enchantments.BANE_OF_ARTHROPODS))) {
            grant(player, SurvivalGoal.WEB_BREAKER, "enchanted_melee");
        }
        if (type == EntityTypes.ZOMBIE) {
            grant(player, SurvivalGoal.THREE_THREATS, "zombie");
        } else if (type == EntityTypes.CREEPER) {
            grant(player, SurvivalGoal.THREE_THREATS, "creeper");
            if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() == player
                && player.getMainHandItem().is(ItemTags.SWORDS) && player.distanceToSqr(entity) <= 9.0) {
                grant(player, SurvivalGoal.CLOSE_QUARTERS, "creeper_melee");
            }
        } else if (type == EntityTypes.SKELETON) {
            grant(player, SurvivalGoal.THREE_THREATS, "skeleton");
            if (arrow) {
                grant(player, SurvivalGoal.COUNTERSHOT, "arrow");
            }
        }
    }

    static void built(ServerPlayer player, BlockPos pos, BlockState state, Item item, WorldProgress.Origin origin) {
        var block = state.getBlock();
        var level = player.level();
        if (state.is(Blocks.SEA_PICKLE) && state.getValue(BlockStateProperties.WATERLOGGED)
            && level.getBlockState(pos.below()).is(BlockTags.CORAL_BLOCKS)) {
            grant(player, SurvivalGoal.CORAL_NURSERY, "coral_pickle");
        }
        if (state.is(Blocks.CHEST)) {
            var chest = level.getBlockState(pos);
            if (chest.is(Blocks.CHEST) && chest.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                var side = ChestBlock.getConnectedDirection(chest);
                var neighbor = pos.relative(side);
                var other = level.getBlockState(neighbor);
                if (other.is(Blocks.CHEST) && other.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && ChestBlock.getConnectedDirection(other) == side.getOpposite()
                    && level.getWorldBorder().isWithinBounds(neighbor)) {
                    grant(player, SurvivalGoal.DOUBLE_STORAGE, "double_chest");
                }
            }
        }
        if ((state.is(Blocks.FURNACE) && hasFurnaceHoppers(level, pos))
            || (state.is(Blocks.HOPPER) && (hasFurnaceHoppers(level, pos.above()) || hasFurnaceHoppers(level, pos.below())))) {
            grant(player, SurvivalGoal.KILN_LOOP, "supply_and_output");
        }
        if (block == Blocks.SPONGE && level.getBlockState(pos).is(Blocks.WET_SPONGE)) {
            grant(player, SurvivalGoal.DRY_DOCK, "absorbed_water");
        }
        if ((block instanceof TrapDoorBlock && hasLadderHatch(level, pos, state))
            || (state.is(Blocks.LADDER) && hasLadderHatch(level, pos.above(), level.getBlockState(pos.above())))) {
            grant(player, SurvivalGoal.HATCHWAY, "open_hatch");
        }
        if ((block == Blocks.LANTERN || block == Blocks.SOUL_LANTERN) && state.getValue(LanternBlock.HANGING)) {
            var support = level.getBlockState(pos.above());
            if (support.is(Blocks.IRON_CHAIN) && support.getValue(BlockStateProperties.AXIS) == Direction.Axis.Y) {
                grant(player, SurvivalGoal.HANGING_LIGHT, "chain_lantern");
            }
        }
        if (completesStockroomChute(level, pos, state)) {
            grant(player, SurvivalGoal.STOCKROOM_CHUTE, "hopper_into_barrel");
        }
        if ((block == Blocks.HAY_BLOCK && CampfireBlock.isLitCampfire(level.getBlockState(pos.above())))
            || (CampfireBlock.isLitCampfire(state) && level.getBlockState(pos.below()).is(Blocks.HAY_BLOCK))) {
            grant(player, SurvivalGoal.SMOKE_SIGNAL, "hay_campfire");
        }
        if (completesNexusWorkshop(level, pos, block)) {
            grant(player, SurvivalGoal.NEXUS_WORKSHOP, "workshop");
        }
        if (state.getOptionalValue(BlockStateProperties.WATERLOGGED).orElse(false)) {
            if (state.is(BlockTags.WOODEN_STAIRS)) {
                grant(player, SurvivalGoal.WATERLINE_WORKS, "stair");
            } else if (state.is(BlockTags.WOODEN_FENCES)) {
                grant(player, SurvivalGoal.WATERLINE_WORKS, "fence");
            }
        }
        if (isBridgeSlab(level, pos, state)
            && (hasBridgeSpan(level, pos, Direction.EAST) || hasBridgeSpan(level, pos, Direction.NORTH))) {
            grant(player, SurvivalGoal.BRIDGEWRIGHT, "span");
        }
        if (state.is(BlockTags.CONCRETE) && item instanceof BlockItem blockItem
            && blockItem.getBlock().builtInRegistryHolder().is(BlockTags.CONCRETE_POWDERS)) {
            grant(player, SurvivalGoal.CAST_IN_COLOUR, "hardened");
        }
        if (completesRailhead(level, pos, state)) {
            grant(player, SurvivalGoal.RAILHEAD, "straight_run");
        }
        if (block instanceof NexusBlock && reachedTrailDistance(pos, origin)) {
            grant(player, SurvivalGoal.OUTPOST_NEXUS, "outpost");
        } else if (block == Blocks.CRAFTING_TABLE) {
            grant(player, SurvivalGoal.A_PLACE_TO_WORK, "crafting_table");
        } else if (block == Blocks.FURNACE) {
            grant(player, SurvivalGoal.A_PLACE_TO_WORK, "furnace");
        } else if (block == Blocks.CHEST) {
            grant(player, SurvivalGoal.A_PLACE_TO_WORK, "chest");
        } else if (state.is(BlockTags.WOODEN_DOORS)) {
            grant(player, SurvivalGoal.FRAMED_AND_GLAZED, "door");
        } else if (state.is(BlockTags.WOODEN_STAIRS)) {
            grant(player, SurvivalGoal.FRAMED_AND_GLAZED, "stairs");
        } else if (block == Blocks.GLASS_PANE || block instanceof StainedGlassPaneBlock) {
            grant(player, SurvivalGoal.FRAMED_AND_GLAZED, "pane");
        } else if (block == Blocks.TORCH || block == Blocks.WALL_TORCH
            || block == Blocks.SOUL_TORCH || block == Blocks.SOUL_WALL_TORCH) {
            grant(player, SurvivalGoal.LIGHTS_ALONG_THE_WAY, "torch");
        } else if (block == Blocks.LANTERN || block == Blocks.SOUL_LANTERN) {
            grant(player, SurvivalGoal.LIGHTS_ALONG_THE_WAY, "lantern");
        } else if (state.is(BlockTags.CAMPFIRES)) {
            grant(player, SurvivalGoal.LIGHTS_ALONG_THE_WAY, "campfire");
        } else if (block == Blocks.BLAST_FURNACE) {
            grant(player, SurvivalGoal.SPECIALISTS_WORKSHOP, "blast_furnace");
        } else if (block == Blocks.SMOKER) {
            grant(player, SurvivalGoal.SPECIALISTS_WORKSHOP, "smoker");
        } else if (block == Blocks.STONECUTTER) {
            grant(player, SurvivalGoal.SPECIALISTS_WORKSHOP, "stonecutter");
        } else if (block == Blocks.REPEATER) {
            grant(player, SurvivalGoal.SIGNAL_WORKS, "repeater");
        } else if (block == Blocks.COMPARATOR) {
            grant(player, SurvivalGoal.SIGNAL_WORKS, "comparator");
        } else if (block == Blocks.REDSTONE_LAMP) {
            grant(player, SurvivalGoal.SIGNAL_WORKS, "lamp");
        } else if (block == Blocks.SCAFFOLDING && completesScaffoldingColumn(player, pos)) {
            grant(player, SurvivalGoal.FROM_THE_GROUND_UP, "column");
        } else if ((state.is(Blocks.STONE_PRESSURE_PLATE) || isLowerIronDoor(state)) && completesEntrance(level, pos, state)) {
            grant(player, SurvivalGoal.WORKING_ENTRANCE, "door_and_plate");
        } else if (block == Blocks.BELL) {
            grant(player, SurvivalGoal.TOWN_SQUARE, "bell");
        } else if (block == Blocks.DECORATED_POT) {
            grant(player, SurvivalGoal.TOWN_SQUARE, "pot");
        } else if (state.is(BlockTags.BANNERS)) {
            grant(player, SurvivalGoal.TOWN_SQUARE, "banner");
        } else if (block == Blocks.LECTERN) {
            grant(player, SurvivalGoal.HALL_OF_BOOKS, "lectern");
        } else if (block == Blocks.BOOKSHELF) {
            grant(player, SurvivalGoal.HALL_OF_BOOKS, "bookshelf");
        } else if (block == Blocks.CHISELED_BOOKSHELF) {
            grant(player, SurvivalGoal.HALL_OF_BOOKS, "chiseled_bookshelf");
        } else if ((state.is(Blocks.BEACON) || state.is(BlockTags.BEACON_BASE_BLOCKS)) && completesBeaconBase(level, pos, state)) {
            grant(player, SurvivalGoal.BEACON_BASE, "foundation");
        } else if (block == Blocks.TORCHFLOWER_CROP) {
            grant(player, SurvivalGoal.HEIRLOOM_PLOT, "torchflower");
        } else if (block == Blocks.PITCHER_CROP) {
            grant(player, SurvivalGoal.HEIRLOOM_PLOT, "pitcher");
        }
    }

    static void builtEnd(ServerPlayer player, BlockPos pos, BlockState state) {
        if (state.is(Blocks.CHORUS_FLOWER) && player.level().getBlockState(pos.below()).is(Blocks.END_STONE)) {
            grant(player, SurvivalGoal.CHORUS_GARDENER, "planted_flower");
        }
    }

    private static boolean hasFurnaceHoppers(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.FURNACE) || !level.getBlockState(pos.below()).is(Blocks.HOPPER)) {
            return false;
        }
        var input = level.getBlockState(pos.above());
        return input.is(Blocks.HOPPER) && input.getValue(HopperBlock.FACING) == Direction.DOWN;
    }

    private static boolean hasShelfComparator(ServerLevel level, BlockPos shelf) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var input = shelf.relative(side);
            var comparator = level.getBlockState(input);
            if (comparator.is(Blocks.COMPARATOR) && comparator.getValue(ComparatorBlock.FACING) == side.getOpposite()
                && level.getWorldBorder().isWithinBounds(input)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLadderHatch(ServerLevel level, BlockPos pos, BlockState hatch) {
        if (!(hatch.getBlock() instanceof TrapDoorBlock) || !hatch.getValue(TrapDoorBlock.OPEN)) {
            return false;
        }
        var ladder = level.getBlockState(pos.below());
        return ladder.is(Blocks.LADDER) && ladder.getValue(LadderBlock.FACING) == hatch.getValue(TrapDoorBlock.FACING);
    }

    private static boolean completesStockroomChute(ServerLevel level, BlockPos pos, BlockState state) {
        var border = level.getWorldBorder();
        if (state.is(Blocks.HOPPER)) {
            var output = pos.relative(state.getValue(HopperBlock.FACING));
            return border.isWithinBounds(output) && level.getBlockState(output).is(Blocks.BARREL);
        }
        if (state.is(Blocks.BARREL)) {
            for (Direction direction : Direction.values()) {
                var neighbor = pos.relative(direction);
                if (border.isWithinBounds(neighbor)) {
                    var hopper = level.getBlockState(neighbor);
                    if (hopper.is(Blocks.HOPPER) && hopper.getValue(HopperBlock.FACING) == direction.getOpposite()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static void brushed(ServerPlayer player, BlockState state) {
        if (state.is(Blocks.SUSPICIOUS_SAND)) {
            grant(player, SurvivalGoal.LAYERS_OF_HISTORY, "sand");
        } else if (state.is(Blocks.SUSPICIOUS_GRAVEL)) {
            grant(player, SurvivalGoal.LAYERS_OF_HISTORY, "gravel");
        }
    }

    private static boolean completesRailhead(ServerLevel level, BlockPos pos, BlockState placed) {
        if (placed.is(Blocks.POWERED_RAIL)) {
            return hasRailhead(level, pos, null);
        }
        if (placed.is(Blocks.RAIL)) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (hasRailhead(level, pos.relative(direction), direction.getAxis())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasRailhead(ServerLevel level, BlockPos center, Direction.Axis requiredAxis) {
        var border = level.getWorldBorder();
        if (!border.isWithinBounds(center)) {
            return false;
        }
        var powered = level.getBlockState(center);
        if (!powered.is(Blocks.POWERED_RAIL)) {
            return false;
        }
        var shape = powered.getValue(PoweredRailBlock.SHAPE);
        var direction = switch (shape) {
            case NORTH_SOUTH -> Direction.NORTH;
            case EAST_WEST -> Direction.EAST;
            default -> null;
        };
        return direction != null && (requiredAxis == null || direction.getAxis() == requiredAxis)
            && isStraightRail(level, center.relative(direction), shape)
            && isStraightRail(level, center.relative(direction.getOpposite()), shape);
    }

    private static boolean isStraightRail(ServerLevel level, BlockPos pos, RailShape shape) {
        if (!level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        var state = level.getBlockState(pos);
        return state.is(Blocks.RAIL) && state.getValue(RailBlock.SHAPE) == shape;
    }

    private static boolean hasBridgeSpan(ServerLevel level, BlockPos center, Direction direction) {
        int needed = 4 - countBridgeSlabs(level, center, direction, 4);
        return countBridgeSlabs(level, center, direction.getOpposite(), needed) == needed;
    }

    private static int countBridgeSlabs(ServerLevel level, BlockPos center, Direction direction, int limit) {
        int count = 0;
        for (int distance = 1; distance <= limit; distance++) {
            var pos = center.relative(direction, distance);
            if (!level.getWorldBorder().isWithinBounds(pos) || !isBridgeSlab(level, pos, level.getBlockState(pos))) {
                break;
            }
            count++;
        }
        return count;
    }

    private static boolean isBridgeSlab(ServerLevel level, BlockPos pos, BlockState state) {
        return state.is(BlockTags.WOODEN_SLABS) && state.getOptionalValue(SlabBlock.TYPE).orElse(SlabType.DOUBLE) != SlabType.DOUBLE
            && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    private static boolean completesNexusWorkshop(ServerLevel level, BlockPos pos, Block placed) {
        if (placed instanceof NexusBlock) {
            return hasNexusWorkshop(level, pos, placed);
        }
        if (placed != Blocks.CRAFTING_TABLE && placed != Blocks.SMITHING_TABLE) {
            return false;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var center = pos.relative(direction);
            if (hasNexusWorkshop(level, center, level.getBlockState(center).getBlock())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasNexusWorkshop(ServerLevel level, BlockPos center, Block block) {
        var border = level.getWorldBorder();
        if (!(block instanceof NexusBlock nexus) || !nexus.tier().supports(NexusTier.ADVANCED)
            || !border.isWithinBounds(center)) {
            return false;
        }
        boolean crafting = false;
        boolean smithing = false;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var neighbor = center.relative(direction);
            if (border.isWithinBounds(neighbor)) {
                var station = level.getBlockState(neighbor);
                crafting |= station.is(Blocks.CRAFTING_TABLE);
                smithing |= station.is(Blocks.SMITHING_TABLE);
            }
        }
        return crafting && smithing;
    }

    private static boolean completesBeaconBase(ServerLevel level, BlockPos pos, BlockState placed) {
        if (placed.is(Blocks.BEACON)) {
            return hasBeaconFoundation(level, pos);
        }
        var layer = pos.above();
        for (BlockPos candidate : BlockPos.betweenClosed(layer.north().west(), layer.south().east())) {
            if (level.getWorldBorder().isWithinBounds(candidate)
                && level.getBlockState(candidate).is(Blocks.BEACON) && hasBeaconFoundation(level, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasBeaconFoundation(ServerLevel level, BlockPos beacon) {
        var center = beacon.below();
        for (BlockPos block : BlockPos.betweenClosed(center.north().west(), center.south().east())) {
            if (!level.getWorldBorder().isWithinBounds(block) || !level.getBlockState(block).is(BlockTags.BEACON_BASE_BLOCKS)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isLowerIronDoor(BlockState state) {
        return state.is(Blocks.IRON_DOOR) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    private static boolean completesEntrance(ServerLevel level, BlockPos pos, BlockState placed) {
        boolean placedPlate = placed.is(Blocks.STONE_PRESSURE_PLATE);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var neighbor = pos.relative(direction);
            if (!level.getWorldBorder().isWithinBounds(neighbor)) {
                continue;
            }
            var state = level.getBlockState(neighbor);
            if (placedPlate ? isLowerIronDoor(state) : state.is(Blocks.STONE_PRESSURE_PLATE)) {
                return true;
            }
        }
        return false;
    }

    private static boolean completesScaffoldingColumn(ServerPlayer player, BlockPos top) {
        for (int below = 1; below < 6; below++) {
            if (!player.level().getBlockState(top.below(below)).is(Blocks.SCAFFOLDING)) {
                return false;
            }
        }
        return true;
    }

    static void explored(ServerPlayer player, BlockPos pos, WorldProgress.Origin origin, Holder<Biome> biome) {
        var village = find(player, SurvivalGoal.VILLAGE_VISITOR);
        if (village != null && !player.getAdvancements().getOrStartProgress(village).isDone()
            && player.level().structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE).isValid()) {
            player.getAdvancements().award(village, "village");
        }
        if (reachedTrailDistance(pos, origin)) {
            grant(player, SurvivalGoal.FIRST_TRAIL, "distance");
            if (player.getVehicle() instanceof Horse horse && horse.isTamed()) {
                grant(player, SurvivalGoal.TRAIL_RIDER, "mounted_distance");
            } else if (player.getVehicle() instanceof AbstractChestedHorse mount
                && (mount.getType() == EntityTypes.DONKEY || mount.getType() == EntityTypes.MULE)
                && mount.hasChest() && mount.getControllingPassenger() == player) {
                for (int slot = 0; slot < mount.getInventorySize(); slot++) {
                    if (!mount.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + slot).get().isEmpty()) {
                        grant(player, SurvivalGoal.OVERLAND_FREIGHT, "cargo_ride");
                        break;
                    }
                }
            }
        }
        if (biome.is(BiomeTags.IS_RIVER)) {
            grant(player, SurvivalGoal.WATERS_EDGE, "river");
        }
        if (biome.is(BiomeTags.IS_OCEAN)) {
            grant(player, SurvivalGoal.WATERS_EDGE, "ocean");
        }
        if (pos.getY() >= 120 && biome.is(BiomeTags.IS_MOUNTAIN)) {
            grant(player, SurvivalGoal.ABOVE_THE_TREE_LINE, "height");
        }
        if (biome.is(BiomeTags.IS_FOREST)) {
            grant(player, SurvivalGoal.FOREST_CIRCUIT, "forest");
        }
        if (biome.is(BiomeTags.IS_TAIGA)) {
            grant(player, SurvivalGoal.FOREST_CIRCUIT, "taiga");
        }
        if (biome.is(BiomeTags.IS_JUNGLE)) {
            grant(player, SurvivalGoal.FOREST_CIRCUIT, "jungle");
        }
        if (pos.getY() <= -40 && !player.level().canSeeSky(pos)) {
            grant(player, SurvivalGoal.BELOW_THE_SURFACE, "depth");
        }
        if (biome.is(BiomeTags.IS_DEEP_OCEAN) && player.getVehicle() instanceof AbstractBoat) {
            grant(player, SurvivalGoal.BLUEWATER_VOYAGE, "deep_ocean_boat");
        }
        if (biome.is(Biomes.DESERT)) {
            grant(player, SurvivalGoal.DRYLANDS_ROUTE, "desert");
        }
        if (biome.is(BiomeTags.IS_SAVANNA)) {
            grant(player, SurvivalGoal.DRYLANDS_ROUTE, "savanna");
        }
        if (biome.is(BiomeTags.IS_BADLANDS)) {
            grant(player, SurvivalGoal.DRYLANDS_ROUTE, "badlands");
        }
        if (pos.getY() >= 128 && player.isFallFlying()) {
            grant(player, SurvivalGoal.HIGH_FLIGHT, "glide");
        }
        if (biome.is(BiomeTags.IS_JUNGLE) && player.onGround() && !player.isPassenger()
            && player.level().getBlockState(pos.below()).is(BlockTags.LEAVES)) {
            grant(player, SurvivalGoal.CANOPY_WALK, "jungle_leaves");
        }
        if (biome.is(Biomes.WARM_OCEAN) && player.isSwimming() && player.isUnderWater()) {
            grant(player, SurvivalGoal.REEF_DIVER, "warm_ocean");
        }
        if (biome.is(Biomes.LUSH_CAVES)) {
            grant(player, SurvivalGoal.CAVE_SURVEY, "lush_caves");
        } else if (biome.is(Biomes.DRIPSTONE_CAVES)) {
            grant(player, SurvivalGoal.CAVE_SURVEY, "dripstone_caves");
        }
        if (player.getVehicle() instanceof AbstractBoat boat && boat.onGround()) {
            var surface = player.level().getBlockState(boat.getOnPos());
            if (surface.is(Blocks.PACKED_ICE) || surface.is(Blocks.BLUE_ICE)) {
                grant(player, SurvivalGoal.ICE_LANE, "ice_boat");
            }
        }
        if (player.onGround() && !player.isPassenger() && player.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS)
            && player.level().getBlockState(player.getOnPos()).is(Blocks.POWDER_SNOW)) {
            grant(player, SurvivalGoal.POWDER_TREK, "leather_boots");
        }
        if (biome.is(Biomes.CHERRY_GROVE)) {
            grant(player, SurvivalGoal.PETALS_AND_PALE_OAKS, "cherry_grove");
        } else if (biome.is(Biomes.PALE_GARDEN)) {
            grant(player, SurvivalGoal.PETALS_AND_PALE_OAKS, "pale_garden");
        }
        if (biome.is(Biomes.SWAMP)) {
            grant(player, SurvivalGoal.MARSH_CIRCUIT, "swamp");
        } else if (biome.is(Biomes.MANGROVE_SWAMP)) {
            grant(player, SurvivalGoal.MARSH_CIRCUIT, "mangrove_swamp");
        }
        if (biome.is(Biomes.SNOWY_SLOPES)) {
            grant(player, SurvivalGoal.FROSTLINE_CIRCUIT, "snowy_slopes");
        } else if (biome.is(Biomes.FROZEN_PEAKS)) {
            grant(player, SurvivalGoal.FROSTLINE_CIRCUIT, "frozen_peaks");
        }
        if (biome.is(Biomes.DEEP_DARK) && pos.getY() < 0 && player.onGround() && !player.isPassenger()
            && player.level().getBlockState(player.getOnPos()).is(Blocks.SCULK)) {
            grant(player, SurvivalGoal.ECHOES_BELOW, "deep_dark_sculk");
        }
        if (biome.is(Biomes.MUSHROOM_FIELDS)) {
            grant(player, SurvivalGoal.MYCELIUM_TRAIL, "mushroom_fields");
        }
        if (player.onGround() && !player.isPassenger() && player.level().getBlockState(player.getOnPos()).is(Blocks.FROSTED_ICE)
            && player.getItemBySlot(EquipmentSlot.FEET).getEnchantments().entrySet().stream()
                .anyMatch(entry -> entry.getKey().is(Enchantments.FROST_WALKER))) {
            grant(player, SurvivalGoal.FROSTFOOT_CROSSING, "frosted_ice");
        }
    }

    static void observedTravel(ServerPlayer player) {
        var level = player.level();
        var border = level.getWorldBorder();
        if (player.isInWater() && !player.isPassenger()) {
            var pos = player.blockPosition();
            var column = level.getBlockState(pos);
            if (column.is(Blocks.BUBBLE_COLUMN) && border.isWithinBounds(pos)) {
                grant(player, SurvivalGoal.RIDE_THE_CURRENT, column.getValue(BubbleColumnBlock.DRAG_DOWN) ? "down" : "up");
            }
        }
        if (player.getVehicle() instanceof AbstractMinecart cart && cart.isOnRails()
            && cart.getDeltaMovement().horizontalDistanceSqr() > 0.0001) {
            var pos = cart.getCurrentBlockPosOrRailBelow();
            var rail = level.getBlockState(pos);
            if (rail.is(Blocks.POWERED_RAIL) && rail.getValue(PoweredRailBlock.POWERED)
                && border.isWithinBounds(pos) && border.isWithinBounds(player.blockPosition())) {
                grant(player, SurvivalGoal.POWERED_PASSAGE, "powered_ride");
            }
        }
    }

    static void exploredDimension(ServerPlayer player, BlockPos pos, WorldProgress.Origin origin, String dimension, Holder<Biome> biome) {
        if (dimension.equals(DimensionRules.NETHER)) {
            if (player.getVehicle() instanceof Strider strider && strider.isInLava()) {
                grant(player, SurvivalGoal.LAVA_FERRYMAN, "lava_ride");
            }
            if (player.onGround() && player.isSprinting() && !player.isPassenger()
                && player.level().getBlockState(player.getOnPos()).is(BlockTags.SOUL_SPEED_BLOCKS)
                && player.getItemBySlot(EquipmentSlot.FEET).getEnchantments().entrySet().stream()
                    .anyMatch(entry -> entry.getKey().is(Enchantments.SOUL_SPEED))) {
                grant(player, SurvivalGoal.SOUL_RUNNER, "soul_speed");
            }
            if (biome.is(Biomes.CRIMSON_FOREST)) {
                grant(player, SurvivalGoal.NETHER_FIELD_NOTES, "crimson");
            } else if (biome.is(Biomes.WARPED_FOREST)) {
                grant(player, SurvivalGoal.NETHER_FIELD_NOTES, "warped");
            } else if (biome.is(Biomes.SOUL_SAND_VALLEY)) {
                grant(player, SurvivalGoal.NETHER_FIELD_NOTES, "valley");
            } else if (biome.is(Biomes.BASALT_DELTAS)) {
                grant(player, SurvivalGoal.BASALT_CIRCUIT, "basalt_deltas");
            } else if (biome.is(Biomes.NETHER_WASTES)) {
                grant(player, SurvivalGoal.BASALT_CIRCUIT, "nether_wastes");
            }
            if (!player.isPassenger() && player.hasEffect(MobEffects.FIRE_RESISTANCE) && player.isEyeInFluid(FluidTags.LAVA)) {
                grant(player, SurvivalGoal.FIREPROOF_DIVE, "lava_dive");
            }
        } else if (dimension.equals(DimensionRules.END)) {
            if (reachedTrailDistance(pos, origin)) {
                grant(player, SurvivalGoal.END_CARTOGRAPHER, "distance");
            }
            if (biome.is(Biomes.END_HIGHLANDS)) {
                grant(player, SurvivalGoal.OUTER_ISLANDS, "highlands");
            } else if (biome.is(Biomes.END_BARRENS)) {
                grant(player, SurvivalGoal.OUTER_ISLANDS, "barrens");
            }
            var level = player.level();
            if (player.isFallFlying() && level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) == level.getMinY()) {
                grant(player, SurvivalGoal.VOID_GLIDE, "over_void");
            }
            if (!player.onGround() && !player.isPassenger() && player.hasEffect(MobEffects.LEVITATION)) {
                grant(player, SurvivalGoal.END_LIFT, "levitation");
            }
        }
    }

    static boolean reachedTrailDistance(BlockPos pos, WorldProgress.Origin origin) {
        long dx = (long) pos.getX() - origin.x();
        long dz = (long) pos.getZ() - origin.z();
        return dx * dx + dz * dz >= 64L * 64L;
    }

    private static AdvancementHolder find(ServerPlayer player, SurvivalGoal goal) {
        return player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, goal.path()));
    }

    private static void grant(ServerPlayer player, SurvivalGoal goal, String criterion) {
        var advancement = find(player, goal);
        if (advancement != null) {
            player.getAdvancements().award(advancement, criterion);
        }
    }
}
