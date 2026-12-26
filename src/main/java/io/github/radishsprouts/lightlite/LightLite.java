package io.github.radishsprouts.lightlite;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.radishsprouts.lightlite.compat.Compat;
import io.github.radishsprouts.lightlite.compat.IrisCompat;
import io.github.radishsprouts.lightlite.compat.Texts;
import io.github.radishsprouts.lightlite.config.LightLiteConfig;
import io.github.radishsprouts.lightlite.render.OverlayRenderer;
import io.github.radishsprouts.lightlite.scan.OverlayManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;

//? if fabric {
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//?} elif neoforge {
/*import io.github.radishsprouts.lightlite.config.LightLiteConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
*///?} elif forge {
/*import io.github.radishsprouts.lightlite.config.LightLiteConfigScreen;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
*///?}

//? if fabric && >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?} elif fabric && >=1.21.11 {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
*///?} elif fabric {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
*///?}

//? if fabric && >=1.19 {
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
//?} elif fabric {
/*import net.fabricmc.fabric.api.client.command.v1.ClientCommandManager;
*///?}

//? if neoforge && >=26.1 {
/*import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
*///?} elif neoforge && <1.21.11 {
/*import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
*///?}

//? if forge && >=1.19 {
/*import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
*///?} elif forge {
/*import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.client.ConfigGuiHandler;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
*///?}

//? if forge && <1.21.11 {
/*import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
*///?}
//? if forge && >=1.20.5 && <1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?}

//? if forge && <1.20.5 {
/*import net.minecraftforge.network.NetworkConstants;
*///?}

//? if fabric {
public final class LightLite implements ClientModInitializer {
//?} elif neoforge {
/*@Mod(value = LightLite.MOD_ID, dist = Dist.CLIENT)
public final class LightLite {
*///?} elif forge {
/*@Mod(LightLite.MOD_ID)
public final class LightLite {
*///?}
    public static final String MOD_ID = "lightlite";
    public static final Logger LOGGER = LoggerFactory.getLogger("LightLite");

    //? if forge && >=1.20.5 && <1.21.11 {
    /*// RenderLevelStageEvent hands out a bare Matrix4f there; reuse one PoseStack
    private static final PoseStack EVENT_POSE = new PoseStack();
    *///?}
    private static KeyMapping toggleKey;
    private static KeyMapping modeKey;
    //? if >=1.21.11 {
    private static KeyMapping.Category category;
    //?} else {
    /*private static final String category = "key.category.lightlite.main";
    *///?}

    // ---------------------------------------------------------------- entrypoint

    //? if fabric {
    @Override
    public void onInitializeClient() {
        initCommon();
        registerFabricKeys();
        ClientTickEvents.END_CLIENT_TICK.register(LightLite::onEndTick);
        registerFabricChunkEvents();
        registerFabricRender();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> OverlayRenderer.get().close());
        registerFabricCommands();
    }
    //?} elif neoforge {
    /*// Chunk load/unload comes from ClientLevelMixin.
    public LightLite(IEventBus modBus, ModContainer container) {
        initCommon();
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            registerNeoCategory(event);
            for (KeyMapping key : allKeys()) event.register(key);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> onEndTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                LightLiteCommand.register(event.getDispatcher()));
        registerNeoRender();
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (c, parent) -> new LightLiteConfigScreen(parent));
    }
    *///?} elif forge && >=1.20.5 {
    /*// TODO verify: context injection and registerDisplayTest on the Forge 1.20.6 build in use.
    public LightLite(FMLJavaModLoadingContext context) {
        initCommon();
        context.registerDisplayTest(IExtensionPoint.DisplayTest.IGNORE_ALL_VERSION);
        registerForgeConfigScreen();
        registerForgeKeys(context);
        registerForgeEvents();
    }
    *///?} elif forge {
    /*public LightLite() {
        initCommon();
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY,
                        (remote, isServer) -> true));
        registerForgeConfigScreen();
        registerForgeKeys();
        registerForgeEvents();
    }
    *///?}

    // ---------------------------------------------------------------- common

    private static void initCommon() {
        LightLiteConfig.load();
        IrisCompat.init();
        createKeys();
    }

    private static void createKeys() {
        createCategory();
        toggleKey = new KeyMapping("key.lightlite.toggle", InputConstants.KEY_F9, category);
        modeKey = new KeyMapping("key.lightlite.mode", InputConstants.KEY_F10, category);
    }

    //? if neoforge && >=1.21.11 {
    /*private static void createCategory() {
        // NeoForge registers the category through RegisterKeyMappingsEvent.
        category = new KeyMapping.Category(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    }
    *///?} elif >=1.21.11 {
    private static void createCategory() {
        category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    }
    //?} else {
    /*private static void createCategory() {
    }
    *///?}

    private static List<KeyMapping> allKeys() {
        return List.of(toggleKey, modeKey);
    }

    private static void onEndTick(Minecraft client) {
        LightLiteConfig cfg = LightLiteConfig.get();
        while (toggleKey.consumeClick()) {
            cfg.enabled = !cfg.enabled;
            LightLiteConfig.save();
            if (client.player != null) {
                Compat.overlayMessage(client.player,
                        Texts.tr(cfg.enabled ? "lightlite.message.enabled" : "lightlite.message.disabled"));
            }
        }
        while (modeKey.consumeClick()) {
            cfg.mode = cfg.mode == LightLiteConfig.Mode.TILE ? LightLiteConfig.Mode.CROSS : LightLiteConfig.Mode.TILE;
            LightLiteConfig.save();
            OverlayManager.get().invalidateMeshes();
            if (client.player != null) {
                Compat.overlayMessage(client.player, Texts.tr("lightlite.message.mode",
                        Texts.tr("lightlite.mode." + cfg.mode.name().toLowerCase(Locale.ROOT))));
            }
        }
        OverlayManager.get().tick(client);
    }

    // ---------------------------------------------------------------- fabric

    //? if fabric && >=26.1 {
    private static void registerFabricKeys() {
        for (KeyMapping key : allKeys()) KeyMappingHelper.registerKeyMapping(key);
    }
    //?} elif fabric {
    /*private static void registerFabricKeys() {
        for (KeyMapping key : allKeys()) KeyBindingHelper.registerKeyBinding(key);
    }
    *///?}

    // ChunkPos is assumed to be a record (x()/z()) from 26.1; public fields x/z before that.
    //? if fabric && >=26.1 {
    private static void registerFabricChunkEvents() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) ->
                OverlayManager.get().onChunkLoaded(chunk.getPos().x(), chunk.getPos().z()));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) ->
                OverlayManager.get().onChunkUnloaded(chunk.getPos().x(), chunk.getPos().z()));
    }
    //?} elif fabric {
    /*private static void registerFabricChunkEvents() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) ->
                OverlayManager.get().onChunkLoaded(chunk.getPos().x, chunk.getPos().z));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) ->
                OverlayManager.get().onChunkUnloaded(chunk.getPos().x, chunk.getPos().z));
    }
    *///?}

    //? if fabric && >=26.1 {
    private static void registerFabricRender() {
        // END_MAIN runs after vanilla closed its main render pass (26.3 keeps it open during terrain events)
        LevelRenderEvents.END_MAIN.register(OverlayRenderer.get()::onEndMain);
        LevelRenderEvents.COLLECT_SUBMITS.register(OverlayRenderer.get()::onCollectSubmits);
    }
    //?} elif fabric && >=1.21.11 {
    /*private static void registerFabricRender() {
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(ctx -> OverlayRenderer.get().renderSubmit(
                ctx.matrices(), ctx.commandQueue(), ctx.worldState().cameraRenderState.pos));
    }
    *///?} elif fabric {
    /*private static void registerFabricRender() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> OverlayRenderer.get().renderLegacy(
                ctx.matrixStack(), ctx.camera().getPosition(), ctx.frustum()));
    }
    *///?}

    //? if fabric && >=1.19 {
    private static void registerFabricCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> LightLiteCommand.register(dispatcher));
    }
    //?} elif fabric {
    /*private static void registerFabricCommands() {
        LightLiteCommand.register(ClientCommandManager.DISPATCHER);
    }
    *///?}

    // ---------------------------------------------------------------- neoforge

    //? if neoforge && >=1.21.11 {
    /*private static void registerNeoCategory(RegisterKeyMappingsEvent event) {
        event.registerCategory(category);
    }
    *///?} elif neoforge {
    /*private static void registerNeoCategory(RegisterKeyMappingsEvent event) {
    }
    *///?}

    //? if neoforge && >=26.1 {
    /*private static void registerNeoRender() {
        NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent event) -> OverlayRenderer.get().renderSubmit(
                event.getPoseStack(), event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState.pos));
    }
    *///?} elif neoforge && <1.21.11 {
    /*private static void registerNeoRender() {
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                //? if >=1.20.5 {
                /*EVENT_POSE.last().pose().set(event.getPoseStack());
                OverlayRenderer.get().renderLegacy(
                        EVENT_POSE, event.getCamera().getPosition(), event.getFrustum());
                *///?} else {
                /*OverlayRenderer.get().renderLegacy(
                        event.getPoseStack(), event.getCamera().getPosition(), event.getFrustum());
                *///?}
            }
        });
    }
    *///?} elif neoforge {
    /*private static void registerNeoRender() {
        // 1.21.11: rendered from LevelRendererMixin.
    }
    *///?}

    // ---------------------------------------------------------------- forge

    //? if forge && >=1.19 {
    /*private static void registerForgeConfigScreen() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new LightLiteConfigScreen(parent)));
    }
    *///?} elif forge {
    /*private static void registerForgeConfigScreen() {
        ModLoadingContext.get().registerExtensionPoint(ConfigGuiHandler.ConfigGuiFactory.class,
                () -> new ConfigGuiHandler.ConfigGuiFactory((mc, parent) -> new LightLiteConfigScreen(parent)));
    }
    *///?}

    //? if forge && >=1.21.11 {
    /*private static void registerForgeKeys(FMLJavaModLoadingContext context) {
        RegisterKeyMappingsEvent.BUS.addListener(event -> {
            for (KeyMapping key : allKeys()) event.register(key);
        });
    }
    *///?} elif forge && >=1.20.5 {
    /*private static void registerForgeKeys(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener((RegisterKeyMappingsEvent event) -> {
            for (KeyMapping key : allKeys()) event.register(key);
        });
    }
    *///?} elif forge && >=1.19 {
    /*private static void registerForgeKeys() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener((RegisterKeyMappingsEvent event) -> {
            for (KeyMapping key : allKeys()) event.register(key);
        });
    }
    *///?} elif forge {
    /*private static void registerForgeKeys() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLClientSetupEvent event) ->
                event.enqueueWork(() -> {
                    for (KeyMapping key : allKeys()) ClientRegistry.registerKeyBinding(key);
                }));
    }
    *///?}

    //? if forge && >=1.21.11 {
    /*// Rendering comes from LevelRendererMixin, chunk load/unload from ClientLevelMixin.
    private static void registerForgeEvents() {
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> onEndTick(Minecraft.getInstance()));
        RegisterClientCommandsEvent.BUS.addListener(event -> LightLiteCommand.register(event.getDispatcher()));
    }
    *///?} elif forge && >=1.20.5 {
    /*private static void registerForgeEvents() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) onEndTick(Minecraft.getInstance());
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                LightLiteCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                EVENT_POSE.last().pose().set(event.getPoseStack());
                OverlayRenderer.get().renderLegacy(
                        EVENT_POSE, event.getCamera().getPosition(), event.getFrustum());
            }
        });
    }
    *///?} elif forge {
    /*private static void registerForgeEvents() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) onEndTick(Minecraft.getInstance());
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                LightLiteCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                OverlayRenderer.get().renderLegacy(
                        event.getPoseStack(), event.getCamera().getPosition(), event.getFrustum());
            }
        });
    }
    *///?}
}
