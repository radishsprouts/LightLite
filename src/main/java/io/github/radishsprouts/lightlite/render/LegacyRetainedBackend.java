package io.github.radishsprouts.lightlite.render;

//? if <1.21.11 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import io.github.radishsprouts.lightlite.scan.Region;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
*///?}
//? if <1.20 {
/*import com.mojang.math.Matrix4f;
*///?}
//? if >=1.20 && <1.21.11 {
/*import org.joml.Matrix4f;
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
 * Path for versions before 1.21.11: keeps one static vertex buffer per region mesh and draws
 * the visible ranges with the stock position-color shader, without per-frame vertex emission.
 * A no-op from 1.21.11 on.
 */
final class LegacyRetainedBackend implements MeshBackend {
    /**
     * Set by {@link #submit} when it cannot draw because the stock shader has been replaced
     * or the vertex format is not the expected one; submit then returns -1.
     */
    public boolean shaderReplaced;

    @Override
    public String name() {
        return "legacy-retained";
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

    @Override
    public void close() {
    }
    //?} else {
    /*private static final int GL_TRIANGLES = 0x0004;
    private static final int GL_UNSIGNED_INT = 0x1405;
    private static final int GL_ARRAY_BUFFER = 0x8892;
    private static final int GL_ELEMENT_ARRAY_BUFFER = 0x8893;
    private static final int GL_STATIC_DRAW = 0x88E4;

    // 3 floats of position and 4 bytes of color
    private static final int VERTEX_BYTES = 16;
    // 6 unsigned int indices
    private static final int INDEX_BYTES_PER_QUAD = 24;
    private static final int INITIAL_INDEX_QUADS = 16384;
    private static final int INITIAL_STAGING_BYTES = 65536;

    private static final class GlMesh {
        int vbo;
        int vao;
    }

    private final Matrix4f baseMatrix = new Matrix4f();
    private final Matrix4f regionMatrix = new Matrix4f();
    private ByteBuffer staging;
    private int indexBuffer;
    private int indexCapacity;

    @Override
    public void upload(RegionMesh mesh, MeshBuilder builder) {
        int quads = builder.vertexCount >> 2;
        if (quads == 0) {
            release(mesh);
            return;
        }
        ByteBuffer data = fillStaging(builder, quads * 4);

        BufferUploader.reset();
        ensureIndexCapacity(quads);
        GlMesh gl = mesh.gpu instanceof GlMesh existing ? existing : createMesh();
        // Re-specifying the data of the same buffer name orphans the old storage
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, gl.vbo);
        GlStateManager._glBufferData(GL_ARRAY_BUFFER, data, GL_STATIC_DRAW);
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, 0);

        mesh.gpu = gl;
        mesh.quads = quads;
        mesh.gpuBytes = (long) quads * 4 * VERTEX_BYTES;
        mesh.cpuPositions = null;
        mesh.cpuColors = null;
    }

    // Returns the staging buffer with position 0 and limit at the end of the written vertices
    private ByteBuffer fillStaging(MeshBuilder builder, int vertices) {
        int bytes = vertices * VERTEX_BYTES;
        if (staging == null || staging.capacity() < bytes) {
            int capacity = staging == null ? INITIAL_STAGING_BYTES : staging.capacity();
            while (capacity < bytes) capacity *= 2;
            staging = staging == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(staging, capacity);
        }
        staging.clear();
        float[] positions = builder.positions;
        int[] colors = builder.colors;
        for (int v = 0, p = 0; v < vertices; v++, p += 3) {
            int argb = colors[v];
            // ARGB to ABGR, which is R, G, B, A in little-endian memory
            int abgr = (argb & 0xFF00FF00) | ((argb >>> 16) & 0xFF) | ((argb & 0xFF) << 16);
            staging.putFloat(positions[p]).putFloat(positions[p + 1]).putFloat(positions[p + 2]).putInt(abgr);
        }
        staging.flip();
        return staging;
    }

    // All VAOs share this buffer. It grows under the same name, so their bindings stay valid.
    private void ensureIndexCapacity(int quads) {
        if (indexBuffer != 0 && quads <= indexCapacity) return;
        int capacity = indexCapacity == 0 ? INITIAL_INDEX_QUADS : indexCapacity;
        while (capacity < quads) capacity *= 2;

        ByteBuffer indices = MemoryUtil.memAlloc(capacity * INDEX_BYTES_PER_QUAD);
        try {
            for (int q = 0, v = 0; q < capacity; q++, v += 4) {
                indices.putInt(v).putInt(v + 1).putInt(v + 2);
                indices.putInt(v + 2).putInt(v + 3).putInt(v);
            }
            indices.flip();
            if (indexBuffer == 0) indexBuffer = GlStateManager._glGenBuffers();
            // Uploaded through GL_ARRAY_BUFFER so that no VAO's element binding is touched
            GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, indexBuffer);
            GlStateManager._glBufferData(GL_ARRAY_BUFFER, indices, GL_STATIC_DRAW);
            GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, 0);
            indexCapacity = capacity;
        } finally {
            MemoryUtil.memFree(indices);
        }
    }

    private GlMesh createMesh() {
        GlMesh gl = new GlMesh();
        gl.vbo = GlStateManager._glGenBuffers();
        gl.vao = GlStateManager._glGenVertexArrays();
        GlStateManager._glBindVertexArray(gl.vao);
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, gl.vbo);
        DefaultVertexFormat.POSITION_COLOR.setupBufferState();
        GlStateManager._glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        GlStateManager._glBindVertexArray(0);
        GlStateManager._glBindBuffer(GL_ARRAY_BUFFER, 0);
        return gl;
    }

    @Override
    public void release(RegionMesh mesh) {
        if (mesh.gpu instanceof GlMesh gl) {
            GlStateManager._glDeleteVertexArrays(gl.vao);
            GlStateManager._glDeleteBuffers(gl.vbo);
        }
        mesh.gpu = null;
        mesh.quads = 0;
        mesh.gpuBytes = 0;
        mesh.cpuPositions = null;
        mesh.cpuColors = null;
    }

    @Override
    public int submit(OverlayRenderer.Frame frame, DrawList draws) {
        if (!hasQuads(draws)) return 0;

        var shader = DefaultVertexFormat.POSITION_COLOR.getVertexSize() == VERTEX_BYTES ? stockShader() : null;
        if (shader == null || shader.MODEL_VIEW_MATRIX == null || shader.PROJECTION_MATRIX == null
                || shader.COLOR_MODULATOR == null) {
            shaderReplaced = true;
            return -1;
        }
        shaderReplaced = false;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int calls = 0;
        try {
            BufferUploader.reset();
            loadBaseMatrix(frame);
            shader.PROJECTION_MATRIX.set(RenderSystem.getProjectionMatrix());
            shader.COLOR_MODULATOR.set(1.0F, 1.0F, 1.0F, 1.0F);
            shader.apply();

            RegionMesh current = null;
            for (int i = 0; i < draws.size; i++) {
                int count = draws.quadCount[i];
                RegionMesh mesh = draws.meshes[i];
                if (count <= 0 || !(mesh.gpu instanceof GlMesh gl)) continue;
                if (mesh != current) {
                    current = mesh;
                    Region region = draws.regions[i];
                    // Subtract in double precision before narrowing to float
                    translateRegionMatrix((float) (region.originX() - frame.camX), (float) -frame.camY,
                            (float) (region.originZ() - frame.camZ));
                    shader.MODEL_VIEW_MATRIX.set(regionMatrix);
                    shader.MODEL_VIEW_MATRIX.upload();
                    GlStateManager._glBindVertexArray(gl.vao);
                }
                GlStateManager._drawElements(GL_TRIANGLES, count * 6, GL_UNSIGNED_INT,
                        (long) draws.firstQuad[i] * INDEX_BYTES_PER_QUAD);
                calls++;
            }
        } finally {
            GlStateManager._glBindVertexArray(0);
            shader.clear();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
        return calls;
    }

    private static boolean hasQuads(DrawList draws) {
        for (int i = 0; i < draws.size; i++) {
            if (draws.quadCount[i] > 0 && draws.meshes[i].gpu instanceof GlMesh) return true;
        }
        return false;
    }

    @Override
    public void close() {
        if (indexBuffer != 0) {
            GlStateManager._glDeleteBuffers(indexBuffer);
            indexBuffer = 0;
            indexCapacity = 0;
        }
        if (staging != null) {
            MemoryUtil.memFree(staging);
            staging = null;
        }
    }
    *///?}

    //? if <1.21.4 {
    /*// Selects the position-color shader; null if it is missing or has been replaced
    private static ShaderInstance stockShader() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        ShaderInstance shader = RenderSystem.getShader();
        return shader != null && shader.getClass() == ShaderInstance.class ? shader : null;
    }
    *///?} elif <1.21.11 {
    /*// Selects the position-color shader; null if it is missing or has been replaced
    private static CompiledShaderProgram stockShader() {
        CompiledShaderProgram shader = RenderSystem.setShader(CoreShaders.POSITION_COLOR);
        return shader != null && shader.getClass() == CompiledShaderProgram.class ? shader : null;
    }
    *///?}

    //? if <1.20 {
    /*// The frame's pose holds the camera rotation here
    private void loadBaseMatrix(OverlayRenderer.Frame frame) {
        baseMatrix.load(RenderSystem.getModelViewMatrix());
        baseMatrix.multiply(frame.poseStack.last().pose());
    }

    private void translateRegionMatrix(float x, float y, float z) {
        regionMatrix.load(baseMatrix);
        regionMatrix.multiplyWithTranslation(x, y, z);
    }
    *///?} elif <1.20.5 {
    /*// The frame's pose holds the camera rotation here
    private void loadBaseMatrix(OverlayRenderer.Frame frame) {
        baseMatrix.set(RenderSystem.getModelViewMatrix()).mul(frame.poseStack.last().pose());
    }

    private void translateRegionMatrix(float x, float y, float z) {
        regionMatrix.set(baseMatrix).translate(x, y, z);
    }
    *///?} elif <1.21.11 {
    /*// The model-view matrix already holds the camera rotation here
    private void loadBaseMatrix(OverlayRenderer.Frame frame) {
        baseMatrix.set(RenderSystem.getModelViewMatrix());
    }

    private void translateRegionMatrix(float x, float y, float z) {
        regionMatrix.set(baseMatrix).translate(x, y, z);
    }
    *///?}
}
