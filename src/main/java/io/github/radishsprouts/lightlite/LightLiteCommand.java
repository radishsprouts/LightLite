package io.github.radishsprouts.lightlite;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.radishsprouts.lightlite.compat.Texts;
import io.github.radishsprouts.lightlite.config.LightLiteConfig;
import io.github.radishsprouts.lightlite.render.OverlayRenderer;
import io.github.radishsprouts.lightlite.scan.OverlayManager;
import io.github.radishsprouts.lightlite.util.PerfStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * {@code /lightlite stats} prints LightLite's own cost, the main number to compare
 * against other overlay mods. {@code /lightlite reload} re-reads the JSON config.
 */
final class LightLiteCommand {
    private LightLiteCommand() {
    }

    // The source type differs per loader and is never used, so any dispatcher is accepted.
    static void register(CommandDispatcher<?> dispatcher) {
        build(dispatcher);
    }

    private static <S> void build(CommandDispatcher<S> dispatcher) {
        dispatcher.register(LiteralArgumentBuilder.<S>literal("lightlite")
                .then(LiteralArgumentBuilder.<S>literal("stats").executes(ctx -> {
                    for (String line : statsLines()) feedback(Texts.lit(line));
                    return 1;
                }))
                .then(LiteralArgumentBuilder.<S>literal("resetstats").executes(ctx -> {
                    PerfStats.reset();
                    feedback(Texts.tr("lightlite.message.stats_reset"));
                    return 1;
                }))
                .then(LiteralArgumentBuilder.<S>literal("reload").executes(ctx -> {
                    LightLiteConfig.load();
                    OverlayRenderer.get().resetBackend();
                    OverlayManager.get().rescanAll();
                    feedback(Texts.tr("lightlite.message.reloaded"));
                    return 1;
                })));
    }

    private static void feedback(Component message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        //? if >=26.1 {
        player.sendSystemMessage(message);
        //?} else {
        /*player.displayClientMessage(message, false);
        *///?}
    }

    static String[] statsLines() {
        return new String[] {
                "[LightLite] backend=" + PerfStats.backend
                        + " active=" + OverlayManager.get().isActive(),
                String.format(Locale.ROOT, "scan: %.3f ms/tick avg, %.3f ms peak, %d sections scanned total",
                        PerfStats.scanMsPerTick, PerfStats.scanMsPeak, PerfStats.sectionsScanned),
                String.format(Locale.ROOT, "render: %.1f us/frame (mesh rebuild %.1f us), %d draw calls, %d quads, %d columns culled",
                        PerfStats.renderUsPerFrame, PerfStats.rebuildUsPerFrame, PerfStats.drawCalls,
                        PerfStats.drawnQuads, PerfStats.culledColumns),
                String.format(Locale.ROOT, "cache: %d markers, %d sections (%d pending), %d regions",
                        PerfStats.markers, PerfStats.trackedSections, PerfStats.pendingSections, PerfStats.regions),
                String.format(Locale.ROOT, "gpu: %.1f KiB resident, %.1f KiB uploaded total",
                        PerfStats.gpuBytes / 1024.0, PerfStats.uploadedBytes / 1024.0),
        };
    }
}
