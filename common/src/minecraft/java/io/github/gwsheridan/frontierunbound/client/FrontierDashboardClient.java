package io.github.gwsheridan.frontierunbound.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.gwsheridan.frontierunbound.ChunkBoundary;
import io.github.gwsheridan.frontierunbound.FrontierBorder;
import io.github.gwsheridan.frontierunbound.FrontierDashboardNetwork;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public final class FrontierDashboardClient {
    public static final KeyMapping OPEN = new KeyMapping("key.frontierunbound.dashboard", InputConstants.Type.KEYBOARD,
        InputConstants.KEY_M, KeyMapping.Category.register(Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "controls")));
    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.ROOT);

    private FrontierDashboardClient() {
    }

    public static void tick(Minecraft minecraft) {
        if (minecraft.level != null) {
            var payload = latest();
            var overview = minecraft.level.dimension() == Level.OVERWORLD && payload != null ? payload.overview() : null;
            var bounds = overview == null ? null : overview.bounds();
            var map = overview == null ? null : overview.chunkMap();
            var chunks = map == null ? null : new ChunkBoundary(overview.originX(), overview.originZ(), map.territory());
            if (chunks != null) {
                bounds = chunks.bootstrapBounds();
            }
            FrontierBorder.apply(minecraft.level.getWorldBorder(), bounds, chunks);
            var team = overview == null ? null : payload.team();
            var individual = overview == null ? null : payload.individual();
            var race = overview == null ? null : payload.competition();
            int reach = individual != null ? individual.reach() : team == null ? 0 : team.reach();
            if (race != null) {
                reach = race.reach();
            }
            var scope = reach == 0 ? null : TerritoryBounds.start(
                new WorldProgress.Origin(overview.originX(), 0, overview.originZ()), reach);
            FrontierBorder.applyClientReach(minecraft.level.getWorldBorder(), scope);
            var listener = minecraft.getConnection();
            var tier = listener == null ? null : FrontierDashboardNetwork.consumeNexusRequest(listener.getConnection());
            if (tier != null && minecraft.gui.screen() == null) {
                minecraft.gui.setScreen(new NexusScreen(tier));
            }
        }
        while (OPEN.consumeClick()) {
            if (minecraft.level != null && minecraft.gui.screen() == null) {
                minecraft.gui.setScreen(new DashboardScreen(null));
            }
        }
    }

    static ProgressOverview overview() {
        var payload = latest();
        return payload == null ? null : payload.overview();
    }

    static boolean hasCommand(String command) {
        var connection = Minecraft.getInstance().getConnection();
        var frontier = connection == null ? null : connection.getCommands().getRoot().getChild("frontier");
        return frontier != null && frontier.getChild(command) != null;
    }

    static FrontierDashboardPayload latest() {
        var minecraft = Minecraft.getInstance();
        var listener = minecraft.getConnection();
        return minecraft.level == null || listener == null ? null : FrontierDashboardNetwork.latest(listener.getConnection());
    }

    static String format(long value) {
        return NUMBERS.format(value);
    }
}
