package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record FrontierDashboardPayload(ProgressOverview overview, long contribution) implements CustomPacketPayload {
    public static final Type<FrontierDashboardPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "dashboard_v1"));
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
        buffer.writeVarLong(contribution);
    }

    private static FrontierDashboardPayload read(RegistryFriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) {
            return INACTIVE;
        }
        var overview = new ProgressOverview(buffer.readUtf(80), buffer.readEnum(Difficulty.class), buffer.readVarInt(),
            buffer.readInt(), buffer.readInt(), buffer.readVarLong(), buffer.readVarLong(), buffer.readVarInt(),
            buffer.readVarLong(), buffer.readUtf(80), buffer.readVarLong());
        return new FrontierDashboardPayload(overview, buffer.readVarLong());
    }
}
