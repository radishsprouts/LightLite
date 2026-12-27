package io.github.radishsprouts.lightlite.render;

//? if <1.21.11 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.radishsprouts.lightlite.scan.Region;
import java.util.Arrays;
*///?}
//? if >=1.21 && <1.21.11 {
/*import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
*///?}
//? if <1.21.4 {
/*import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
*///?}
//? if >=1.21.4 && <1.21.11 {
/*import net.minecraft.client.renderer.CompiledShaderProgram;
import net.minecraft.client.renderer.CoreShaders;
*///?}
import io.github.radishsprouts.lightlite.scan.RegionMesh;

/**
 * Path for versions before 1.21.11: keeps meshes on the CPU and draws all visible ranges
 * every frame as one immediate-mode batch of translucent position-color quads.
 * A no-op from 1.21.11 on.
 */
final class LegacyBackend implements MeshBackend {
    /** Whether the last draw saw the stock shader (no shader pack replacing it). */
    public boolean stockShaderActive;

    @Override
    public String name() {
        return "legacy";
    }

    //? if >=1.21.11 {
    @Override
    public void upload(RegionMesh mesh, MeshBuilder builder) {
    }

    @Override
    public void release(RegionMesh mesh) {
    }

    @Override
    public int submit(OverlayRenderer.Frame frame, DrawList draws) {
        return 0;
    }
    //?} else {
    /*private interface VertexSink {
        void vertex(float x, float y, float z, int argb);
    }

    @Override
    public void upload(RegionMesh mesh, MeshBuilder builder) {
        release(mesh);
        int vertices = builder.vertexCount;
        if (vertices == 0) return;
        mesh.cpuPositions = Arrays.copyOf(builder.positions, vertices * 3);
        mesh.cpuColors = Arrays.copyOf(builder.colors, vertices);
        mesh.quads = vertices >> 2;
    }

    @Override
    public void release(RegionMesh mesh) {
        mesh.cpuPositions = null;
        mesh.cpuColors = null;
        mesh.quads = 0;
        mesh.gpuBytes = 0;
    }

    @Override
    public int submit(OverlayRenderer.Frame frame, DrawList draws) {
        if (!hasQuads(draws)) return 0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        try {
            draw(frame, draws);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
        return 1;
    }

    private static boolean hasQuads(DrawList draws) {
        for (int i = 0; i < draws.size; i++) {
            RegionMesh mesh = draws.meshes[i];
            if (draws.quadCount[i] > 0 && mesh.cpuPositions != null && mesh.cpuColors != null) return true;
        }
        return false;
    }

    // Writes every range as camera-relative vertices, subtracting in double precision
    private static void emit(OverlayRenderer.Frame frame, DrawList draws, VertexSink sink) {
        for (int i = 0; i < draws.size; i++) {
            RegionMesh mesh = draws.meshes[i];
            float[] positions = mesh.cpuPositions;
            int[] colors = mesh.cpuColors;
            if (positions == null || colors == null) continue;
            Region region = draws.regions[i];
            double offsetX = region.originX() - frame.camX;
            double offsetZ = region.originZ() - frame.camZ;
            int v = draws.firstQuad[i] * 4;
            int vEnd = v + draws.quadCount[i] * 4;
            for (int p = v * 3; v < vEnd; v++, p += 3) {
                sink.vertex((float) (offsetX + positions[p]), (float) (positions[p + 1] - frame.camY),
                        (float) (offsetZ + positions[p + 2]), colors[v]);
            }
        }
    }
    *///?}

    //? if <1.20.5 {
    /*// The frame's pose holds the camera rotation here
    private void draw(OverlayRenderer.Frame frame, DrawList draws) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var shader = RenderSystem.getShader();
        stockShaderActive = shader != null && shader.getClass() == ShaderInstance.class;
        var matrix = frame.poseStack.last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        emit(frame, draws, (x, y, z, c) -> b.vertex(matrix, x, y, z)
                .color((c >>> 16) & 255, (c >>> 8) & 255, c & 255, c >>> 24).endVertex());
        Tesselator.getInstance().end();
    }
    *///?} elif <1.21 {
    /*// The model-view matrix already holds the camera rotation here
    private void draw(OverlayRenderer.Frame frame, DrawList draws) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var shader = RenderSystem.getShader();
        stockShaderActive = shader != null && shader.getClass() == ShaderInstance.class;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        emit(frame, draws, (x, y, z, c) -> b.vertex(x, y, z)
                .color((c >>> 16) & 255, (c >>> 8) & 255, c & 255, c >>> 24).endVertex());
        Tesselator.getInstance().end();
    }
    *///?} elif <1.21.4 {
    /*// The model-view matrix already holds the camera rotation here
    private void draw(OverlayRenderer.Frame frame, DrawList draws) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var shader = RenderSystem.getShader();
        stockShaderActive = shader != null && shader.getClass() == ShaderInstance.class;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        emit(frame, draws, (x, y, z, c) -> b.addVertex(x, y, z)
                .setColor((c >>> 16) & 255, (c >>> 8) & 255, c & 255, c >>> 24));
        MeshData m = b.build();
        if (m != null) BufferUploader.drawWithShader(m);
    }
    *///?} elif <1.21.11 {
    /*// The model-view matrix already holds the camera rotation here
    private void draw(OverlayRenderer.Frame frame, DrawList draws) {
        var shader = RenderSystem.setShader(CoreShaders.POSITION_COLOR);
        stockShaderActive = shader != null && shader.getClass() == CompiledShaderProgram.class;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        emit(frame, draws, (x, y, z, c) -> b.addVertex(x, y, z)
                .setColor((c >>> 16) & 255, (c >>> 8) & 255, c & 255, c >>> 24));
        MeshData m = b.build();
        if (m != null) BufferUploader.drawWithShader(m);
    }
    *///?}

    @Override
    public void close() {
    }
}
