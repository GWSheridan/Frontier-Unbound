package io.github.gwsheridan.frontierunbound.mixin.client;

import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.client.WorldSetupScreen;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
    @Unique private FrontierSettings frontierSetup;
    @Unique private boolean frontierResumeCreate;

    @Shadow
    private void onCreate() {
        throw new AssertionError();
    }

    @Shadow
    private static Optional<LevelStorageSource.LevelStorageAccess> createNewWorldDirectory(
        Minecraft minecraft, String folder, Path dataPacks
    ) {
        throw new AssertionError();
    }

    @Inject(method = "onCreate", at = @At("HEAD"), cancellable = true)
    private void frontierOpenSetup(CallbackInfo info) {
        CreateWorldScreen screen = (CreateWorldScreen) (Object) this;
        if (frontierResumeCreate) {
            return;
        }
        if (screen.getUiState().getSettings().selectedDimensions().isDebug()) {
            frontierSetup = null;
            return;
        }
        var minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new WorldSetupScreen(screen, frontierSetup, setup -> {
            frontierSetup = setup;
            frontierResumeCreate = true;
            try {
                minecraft.gui.setScreen(screen);
                onCreate();
            } finally {
                frontierResumeCreate = false;
            }
        }));
        info.cancel();
    }

    @Redirect(method = "createNewWorld", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;createNewWorldDirectory"
            + "(Lnet/minecraft/client/Minecraft;Ljava/lang/String;Ljava/nio/file/Path;)Ljava/util/Optional;"))
    private Optional<LevelStorageSource.LevelStorageAccess> frontierSaveSetup(
        Minecraft minecraft, String folder, Path dataPacks
    ) {
        var world = createNewWorldDirectory(minecraft, folder, dataPacks);
        if (frontierSetup == null || world.isEmpty()) {
            return world;
        }
        var access = world.orElseThrow();
        try {
            ProgressFiles.writeSettings(FrontierServer.worldSetupFile(access.getLevelPath(LevelResource.DATA)), frontierSetup);
            return world;
        } catch (IOException e) {
            try {
                access.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            LoggerFactory.getLogger(FrontierServer.MOD_ID).error("Could not save Frontier setup for {}", folder, e);
            return Optional.empty();
        }
    }
}
