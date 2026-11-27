package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class NexusBlock extends Block {
    private static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final NexusTier tier;

    public NexusBlock(NexusTier tier) {
        super(Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(tier))).requiresCorrectToolForDrops()
            .strength(tier == NexusTier.BASIC ? 2.5F : 4.0F, 6.0F)
            .lightLevel(state -> tier == NexusTier.BASIC ? 5 : 8));
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public NexusTier tier() {
        return tier;
    }

    public static Identifier id(NexusTier tier) {
        return Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "nexus_" + tier.id());
    }

    public static Item createItem(NexusTier tier) {
        var id = id(tier);
        return new BlockItem(BuiltInRegistries.BLOCK.getValue(id),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix());
    }

    public static Item item(NexusTier tier) {
        return BuiltInRegistries.ITEM.getValue(id(tier));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            var frontier = FrontierServer.get(serverPlayer.level().getServer());
            if (frontier != null) {
                frontier.openNexus(serverPlayer, pos, tier);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
