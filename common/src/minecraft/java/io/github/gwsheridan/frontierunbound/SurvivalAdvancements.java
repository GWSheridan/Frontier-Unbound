package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.SurvivalGoal;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class SurvivalAdvancements {
    private static final TagKey<Block> DIAMOND_ORES = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("diamond_ores"));
    private static final TagKey<Block> EMERALD_ORES = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("emerald_ores"));

    private SurvivalAdvancements() {}

    static void mined(ServerPlayer player, BlockState state) {
        if (!state.is(BlockTags.ORES)) {
            return;
        }
        grant(player, SurvivalGoal.FIRST_VEIN, "ore");
        if (state.is(BlockTags.COPPER_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "copper");
        }
        if (state.is(BlockTags.IRON_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "iron");
        }
        if (state.is(BlockTags.GOLD_ORES)) {
            grant(player, SurvivalGoal.BASE_METALS, "gold");
        }
        if (state.is(DIAMOND_ORES)) {
            grant(player, SurvivalGoal.RARE_FINDS, "diamond");
        }
        if (state.is(EMERALD_ORES)) {
            grant(player, SurvivalGoal.RARE_FINDS, "emerald");
        }
    }

    static void harvested(ServerPlayer player, BlockState state) {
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
        var basket = find(player, SurvivalGoal.FULL_BASKET);
        if (basket != null) {
            var progress = player.getAdvancements().getOrStartProgress(basket);
            if (!progress.isDone()) {
                for (String criterion : progress.getRemainingCriteria()) {
                    if (criterion.startsWith("crop_")) {
                        player.getAdvancements().award(basket, criterion);
                        break;
                    }
                }
            }
        }
    }

    static void killed(ServerPlayer player, EntityType<?> type, DamageSource source) {
        grant(player, SurvivalGoal.HOLD_THE_LINE, "hostile");
        if (type == EntityTypes.ZOMBIE) {
            grant(player, SurvivalGoal.THREE_THREATS, "zombie");
        } else if (type == EntityTypes.CREEPER) {
            grant(player, SurvivalGoal.THREE_THREATS, "creeper");
        } else if (type == EntityTypes.SKELETON) {
            grant(player, SurvivalGoal.THREE_THREATS, "skeleton");
            if (source.getDirectEntity() instanceof Arrow || source.getDirectEntity() instanceof SpectralArrow) {
                grant(player, SurvivalGoal.COUNTERSHOT, "arrow");
            }
        }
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
