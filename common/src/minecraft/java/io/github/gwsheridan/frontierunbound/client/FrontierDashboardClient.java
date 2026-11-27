package io.github.gwsheridan.frontierunbound.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.gwsheridan.frontierunbound.DirectionalBorder;
import io.github.gwsheridan.frontierunbound.FrontierDashboardNetwork;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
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
            var overview = overview();
            var bounds = minecraft.level.dimension() == Level.OVERWORLD && overview != null ? overview.bounds() : null;
            DirectionalBorder.apply(minecraft.level.getWorldBorder(), bounds);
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

    static FrontierDashboardPayload latest() {
        var minecraft = Minecraft.getInstance();
        var listener = minecraft.getConnection();
        return minecraft.level == null || listener == null ? null : FrontierDashboardNetwork.latest(listener.getConnection());
    }

    static String format(long value) {
        return NUMBERS.format(value);
    }
}
