package io.github.gwsheridan.frontierunbound;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

interface FrontierEncounter {
    Component open(ServerPlayer host);

    Component join(ServerPlayer player);

    Component leave(ServerPlayer player);

    Component start();

    Component stop();

    Component status();
}
