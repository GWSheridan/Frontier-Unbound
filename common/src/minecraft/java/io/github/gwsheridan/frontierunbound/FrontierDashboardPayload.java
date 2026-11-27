package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.ChunkMap;
import io.github.gwsheridan.frontierunbound.progression.ChunkRules;
import io.github.gwsheridan.frontierunbound.progression.ChunkTerritory;
import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.netty.handler.codec.DecoderException;
import java.util.HashSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record FrontierDashboardPayload(ProgressOverview overview, long contribution) implements CustomPacketPayload {
    public static final Type<FrontierDashboardPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "dashboard_v3"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FrontierDashboardPayload> CODEC =
        StreamCodec.of((buffer, value) -> value.write(buffer), FrontierDashboardPayload::read);
    public static final FrontierDashboardPayload INACTIVE = new FrontierDashboardPayload(null, 0);

    @Override
    public Type<FrontierDashboardPayload> type() {
        return TYPE;
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(overview != null);
        if (overview == null) {
            return;
        }
        buffer.writeUtf(overview.stage(), 80);
        buffer.writeEnum(overview.difficulty());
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
    }

    private static FrontierDashboardPayload read(RegistryFriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) {
            return INACTIVE;
        }
        String stage = buffer.readUtf(80);
        var difficulty = buffer.readEnum(Difficulty.class);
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
            expansionXp, nextStage, stageXp, bounds == null ? width : bounds.depth(), bounds, allocated, ready, map);
        return new FrontierDashboardPayload(overview, buffer.readVarLong());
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
}
