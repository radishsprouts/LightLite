package io.github.radishsprouts.lightlite.compat;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?} elif forge {
/*import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
*///?} else {
/*import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.nio.file.Path;

/** Small wrappers around APIs that differ between mod loaders or Minecraft versions. */
public final class Compat {
    private Compat() {
    }

    // ------------------------------------------------------------- loader

    public static Path configDir() {
        //? if fabric {
        return FabricLoader.getInstance().getConfigDir();
        //?} else {
        /*// Forge and NeoForge share the FMLPaths name (the import differs)
        return FMLPaths.CONFIGDIR.get();
        *///?}
    }

    public static boolean isModLoaded(String id) {
        //? if fabric {
        return FabricLoader.getInstance().isModLoaded(id);
        //?} elif forge && >=26.1 {
        /*// Forge 26.1+ made ModList fully static
        return ModList.isLoaded(id);
        *///?} else {
        /*// Forge and NeoForge share the ModList name (the import differs)
        return ModList.get().isLoaded(id);
        *///?}
    }

    // ---------------------------------------------------------- Minecraft

    /** Shows a message above the hotbar. */
    public static void overlayMessage(LocalPlayer player, Component msg) {
        //? if >=26.1 {
        player.sendOverlayMessage(msg);
        //?} else {
        /*player.displayClientMessage(msg, true);
        *///?}
    }

    /** Lowest section Y of the level. */
    public static int minSection(Level level) {
        //? if >=1.21.4 {
        return level.getMinSectionY();
        //?} else {
        /*return level.getMinSection();
        *///?}
    }

    /** Highest section Y of the level (inclusive). */
    public static int maxSectionInclusive(Level level) {
        //? if >=1.21.4 {
        return level.getMaxSectionY();
        //?} else {
        /*// Older getMaxSection() is exclusive
        return level.getMaxSection() - 1;
        *///?}
    }

    /** Whether the client has received light data for this chunk column. */
    public static boolean lightReady(ClientLevel level, int chunkX, int chunkZ) {
        //? if >=1.21.4 {
        return level.getLightEngine().lightOnInColumn(SectionPos.getZeroNode(chunkX, chunkZ));
        //?} elif >=1.20.1 {
        /*// 1.20.1 - 1.21.1
        return level.getLightEngine().lightOnInSection(SectionPos.of(chunkX, 0, chunkZ));
        *///?} else {
        /*// 1.19.2 and older track this on the chunk
        return level.getChunk(chunkX, chunkZ).isClientLightReady();
        *///?}
    }

    public static void setScreen(Screen screen) {
        //? if >=26.2 {
        /*Minecraft.getInstance().gui.setScreen(screen);
        *///?} else {
        Minecraft.getInstance().setScreen(screen);
        //?}
    }
}
