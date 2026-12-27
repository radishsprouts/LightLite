package io.github.radishsprouts.lightlite.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.radishsprouts.lightlite.LightLite;
import io.github.radishsprouts.lightlite.config.LightLiteConfig;
import io.github.radishsprouts.lightlite.scan.OverlayManager;
import io.github.radishsprouts.lightlite.scan.Region;
import io.github.radishsprouts.lightlite.scan.RegionMesh;
import io.github.radishsprouts.lightlite.util.PerfStats;
//? if fabric && >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
//?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?}
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * Glue between the marker cache and the active mesh backend.
 *
 * <p>Per frame it only decides what to draw: chunk columns outside the view frustum are skipped,
 * columns within {@code gridDistance} use the detailed mesh (per-block tiles or crosses), farther ones
 * the merged tile mesh (far fewer vertices; the gaps between tiles are sub-pixel there anyway). Meshes are rebuilt
 * only when their region's markers changed, with a small per-frame cap.
 */
public final class OverlayRenderer {
    private static final OverlayRenderer INSTANCE = new OverlayRenderer();
    private static final int MAX_REBUILDS_PER_FRAME = 8;
    /** Upload cap per frame, so a burst of region rebuilds cannot stall one frame. */
    private static final long MAX_UPLOAD_BYTES_PER_FRAME = 512 * 1024;
    /** Near meshes are freed once every column of the region is this much beyond the grid distance. */
    private static final double NEAR_RELEASE_MARGIN = 32.0;

    /** What a backend and the culling need to know about the frame being rendered. */
    public static final class Frame {
        public final double camX, camY, camZ;
        /** May be {@code null}, which disables column culling. */
        public final Frustum frustum;
        public final PoseStack poseStack;
        //? if >=1.21.11 {
        public final SubmitNodeCollector collector;

        public Frame(Vec3 cam, Frustum frustum, PoseStack poseStack, SubmitNodeCollector collector) {
            this.camX = cam.x;
            this.camY = cam.y;
            this.camZ = cam.z;
            this.frustum = frustum;
            this.poseStack = poseStack;
            this.collector = collector;
        }
        //?} else {
        /*public final Object collector;

        public Frame(Vec3 cam, Frustum frustum, PoseStack poseStack, Object collector) {
            this.camX = cam.x;
            this.camY = cam.y;
            this.camZ = cam.z;
            this.frustum = frustum;
            this.poseStack = poseStack;
            this.collector = collector;
        }
        *///?}
    }

    private final MeshBuilder builder = new MeshBuilder();
    private final DrawList draws = new DrawList();
    private MeshBackend backend;
    private boolean retainedFailed;
    /** Pre-1.21.11: the stock shader was replaced (shader pack), so the CPU backend is in use. */
    private boolean shaderFallback;

    public static OverlayRenderer get() {
        return INSTANCE;
    }

    private MeshBackend backend() {
        if (backend == null) {
            backend = createBackend(LightLiteConfig.get().backend);
            PerfStats.backend = backend.name();
            LightLite.LOGGER.info("Using {} overlay backend", backend.name());
        }
        return backend;
    }

    private MeshBackend createBackend(LightLiteConfig.Backend choice) {
        //? if fabric && >=26.1 {
        // Both backends draw with LightLitePipelines.OVERLAY, which IrisCompat maps onto shader
        // packs, so AUTO keeps the fast path with Iris too; a runtime failure still falls back
        boolean retained = choice != LightLiteConfig.Backend.IMMEDIATE;
        return retained && !retainedFailed ? new RetainedBackend() : new ImmediateBackend();
        //?} elif >=1.21.11 {
        /*return new ImmediateBackend();
        *///?} else {
        /*// Retained VBOs unless the user asked for immediate drawing, a shader pack replaced
        // the stock shader, or retained rendering already failed once
        boolean immediate = choice == LightLiteConfig.Backend.IMMEDIATE
                || Boolean.getBoolean("lightlite.legacy.immediate");
        return immediate || shaderFallback || retainedFailed
                ? new LegacyBackend() : new LegacyRetainedBackend();
        *///?}
    }

    /** Called when the backend setting changes. */
    public void resetBackend() {
        if (backend != null) {
            for (Region region : OverlayManager.get().regions()) {
                release(region);
                region.markDirty();
            }
            backend.close();
            backend = null;
        }
    }

    /** Name of the backend in use, or {@code null} before the first frame. */
    public String backendName() {
        return backend != null ? backend.name() : null;
    }

    public void release(Region region) {
        if (backend != null) {
            backend.release(region.far);
            backend.release(region.near);
        }
    }

    //? if fabric && >=26.1 {
    // LevelRenderEvents.END_MAIN: direct GPU drawing in its own render pass
    public void onEndMain(LevelRenderContext context) {
        if (backend() instanceof RetainedBackend) render(frame(context));
    }

    // LevelRenderEvents.COLLECT_SUBMITS: vanilla submit collector
    public void onCollectSubmits(LevelRenderContext context) {
        if (backend() instanceof ImmediateBackend) render(frame(context));
    }

    private static Frame frame(LevelRenderContext context) {
        var camera = context.levelState().cameraRenderState;
        return new Frame(camera.pos, camera.cullFrustum, context.poseStack(), context.submitNodeCollector());
    }
    //?}

    //? if >=1.21.11 {
    // Submit-collector entry point for loaders without a level render context; no column culling
    public void renderSubmit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 cam) {
        render(new Frame(cam, null, poseStack, collector));
    }
    //?}

    //? if <1.21.11 {
    /*// Immediate-mode entry point for versions before the submit collector path
    public void renderLegacy(PoseStack poseStack, Vec3 cam, Frustum frustum) {
        render(new Frame(cam, frustum, poseStack, null));
    }
    *///?}

    private void render(Frame frame) {
        OverlayManager manager = OverlayManager.get();
        if (!manager.isActive()) {
            PerfStats.drawCalls = 0;
            PerfStats.drawnQuads = 0;
            return;
        }
        long start = System.nanoTime();
        MeshBackend current = backend();
        try {
            collect(frame, manager, current);
            long drawStart = System.nanoTime();
            PerfStats.recordRebuild(drawStart - start);
            int calls = current.submit(frame, draws);
            PerfStats.drawCalls = Math.max(calls, 0);
            //? if <1.21.11 {
            /*if (calls < 0) {
                // A shader pack replaced the stock shader; redraw from the CPU backend
                LightLite.LOGGER.info("Stock shader replaced; falling back to the legacy backend");
                shaderFallback = true;
                resetBackend();
            } else if (shaderFallback && current instanceof LegacyBackend legacy && legacy.stockShaderActive) {
                LightLite.LOGGER.info("Stock shader restored; returning to the retained backend");
                shaderFallback = false;
                resetBackend();
            }
            *///?}
        } catch (RuntimeException e) {
            if (current instanceof RetainedBackend || current instanceof LegacyRetainedBackend) {
                LightLite.LOGGER.error("Retained overlay rendering failed; falling back to the immediate backend", e);
                retainedFailed = true;
                resetBackend();
            } else {
                throw e;
            }
        }
        } finally {
            draws.clear();
        }
        PerfStats.recordRender(System.nanoTime() - start);
    }

    /** Rebuilds what changed and fills {@link #draws} with the visible column ranges. */
    private void collect(Frame frame, OverlayManager manager, MeshBackend current) {
        LightLiteConfig cfg = LightLiteConfig.get();
        double gridDistance = cfg.gridDistance;
        Frustum frustum = frame.frustum;
        Collection<Region> regions = manager.regions();

        int rebuilds = 0;
        long uploadedBytes = 0;
        long gpuBytes = 0;
        int culled = 0;
        for (Region region : regions) {
            RegionMesh far = region.far;
            if (far.dirty && rebuilds < MAX_REBUILDS_PER_FRAME && (rebuilds == 0 || uploadedBytes < MAX_UPLOAD_BYTES_PER_FRAME)) {
                builder.build(region, far, manager, cfg, true);
                current.upload(far, builder);
                uploadedBytes += (long) builder.quads() * 64;
                far.dirty = false;
                rebuilds++;
            }
            gpuBytes += far.gpuBytes;

            double nearest = Double.MAX_VALUE;
            for (int c = 0; c < RegionMesh.COLUMNS; c++) {
                if (far.columnQuads[c] == 0) continue;
                int x0 = region.originX() + ((c & 3) << 4);
                int z0 = region.originZ() + ((c >> 2) << 4);
                double dist = horizontalDistance(frame.camX, frame.camZ, x0, z0);
                nearest = Math.min(nearest, dist);
                if (frustum != null && !frustum.isVisible(new AABB(x0, far.columnMinY[c], z0, x0 + 16, far.columnMaxY[c] + 1.1, z0 + 16))) {
                    culled++;
                    continue;
                }
                RegionMesh mesh = far;
                if (dist <= gridDistance) {
                    RegionMesh near = region.near;
                    if (near.dirty && rebuilds < MAX_REBUILDS_PER_FRAME && (rebuilds == 0 || uploadedBytes < MAX_UPLOAD_BYTES_PER_FRAME)) {
                        builder.build(region, near, manager, cfg, false);
                        current.upload(near, builder);
                        uploadedBytes += (long) builder.quads() * 64;
                        near.dirty = false;
                        rebuilds++;
                    }
                    // Until the near mesh is current, the merged one shows the same markers
                    if (!near.dirty && near.hasData()) mesh = near;
                }
                if (mesh.columnQuads[c] > 0) draws.add(region, mesh, mesh.columnStart[c], mesh.columnQuads[c]);
            }

            if (region.near.hasData() && nearest > gridDistance + NEAR_RELEASE_MARGIN) {
                current.release(region.near);
                region.near.dirty = true;
            }
            gpuBytes += region.near.gpuBytes;
        }
        PerfStats.gpuBytes = gpuBytes;
        PerfStats.culledColumns = culled;
        PerfStats.drawnQuads = sumQuads();
    }

    private int sumQuads() {
        int sum = 0;
        for (int i = 0; i < draws.size; i++) sum += draws.quadCount[i];
        return sum;
    }

    /** Distance from the camera to the nearest point of a 16x16 column, ignoring height. */
    private static double horizontalDistance(double camX, double camZ, int x0, int z0) {
        double dx = Math.max(Math.max(x0 - camX, 0), camX - (x0 + 16));
        double dz = Math.max(Math.max(z0 - camZ, 0), camZ - (z0 + 16));
        return Math.sqrt(dx * dx + dz * dz);
    }

    public void close() {
        if (backend != null) {
            for (Region region : OverlayManager.get().regions()) release(region);
            backend.close();
            backend = null;
        }
    }
}
