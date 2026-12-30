package dev.dynamicnature.shaders.scene;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionBuffers;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * A picture of the world as the light sees it.
 *
 * <p>Drawing hundreds of pieces of the world at once would make the game stutter. So the map is drawn in portions into
 * a hidden picture, while the finished one from before stays in use. When the hidden one is complete, they change
 * places. The blocks themselves are not computed again: Minecraft already keeps their shapes on the graphics card.</p>
 */
final class ShadowMap implements AutoCloseable {
    private static final int SECTION = 16;
    /** Pieces of the world that lie deeper below the surface than this cannot be reached by any light from above. */
    private static final int DEEP = 40;
    /** Bytes for one matrix and for one position. */
    private static final int MATRIX = 64;
    private static final int POSITION = 16;

    private final String name;
    private final int pixels;
    private final int portion;
    private final List<ChunkSectionLayer> layers;
    private final List<RenderSection> waiting = new ArrayList<>();
    private final MappableRingBuffer numbers;
    /** Graphics cards only accept blocks of numbers that start at multiples of this. */
    private final int spacing;

    private TextureTarget shown;
    private TextureTarget hidden;
    private @Nullable ShadowView shownView;
    private @Nullable ShadowView hiddenView;
    private int next;

    /**
     * @param pixels  width and height of the picture
     * @param portion how many pieces of the world are drawn in one go
     * @param layers  which kinds of blocks stop the light
     */
    ShadowMap(String name, int pixels, int portion, ChunkSectionLayer... layers) {
        this.name = name;
        this.pixels = pixels;
        this.portion = portion;
        this.layers = List.of(layers);
        this.spacing = Math.max(MATRIX, RenderSystem.getDevice().getUniformOffsetAlignment());
        this.numbers = new MappableRingBuffer(() -> "Dynamic Nature " + name + " positions",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, spacing * (portion + 1));
        this.shown = new TextureTarget("Dynamic Nature " + name + " A", pixels, pixels, true);
        this.hidden = new TextureTarget("Dynamic Nature " + name + " B", pixels, pixels, true);
    }

    /** Whether a new map has been started and is not finished yet. */
    boolean isBusy() {
        return hiddenView != null;
    }

    /** The finished map, or {@code null} as long as there is none. */
    @Nullable ShadowView view() {
        return shownView;
    }

    GpuTextureView depth() {
        return shown.getDepthTextureView();
    }

    float pixelSize() {
        return 1.0F / pixels;
    }

    /** Starts a new map. The pieces of the world that it needs are only collected here. */
    void begin(Minecraft minecraft, ClientLevel level, ShadowView view) {
        waiting.clear();
        next = 0;
        // Another mod that draws the blocks itself, such as Sodium, leaves this list empty. Then there are no shadows.
        ViewArea area = minecraft.levelRenderer.viewArea;
        if (area == null) return;

        int middleX = Math.floorDiv((int) view.middleX(), SECTION);
        int middleZ = Math.floorDiv((int) view.middleZ(), SECTION);
        int around = Math.min(view.sectionsAround(), minecraft.options.getEffectiveRenderDistance() + 1);
        for (int chunkX = middleX - around; chunkX <= middleX + around; chunkX++) {
            for (int chunkZ = middleZ - around; chunkZ <= middleZ + around; chunkZ++) {
                int x = chunkX * SECTION;
                int z = chunkZ * SECTION;
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + SECTION / 2, z + SECTION / 2);
                int lowest = Math.max(level.getMinY(), Math.floorDiv(surface - DEEP, SECTION) * SECTION);
                for (int y = lowest; y <= level.getMaxY(); y += SECTION) {
                    if (view.sees(x, y, z)) collect(area.getRenderSectionAt(new BlockPos(x, y, z)), x, y, z);
                }
            }
        }
        hiddenView = view;
    }

    private void collect(@Nullable RenderSection section, int x, int y, int z) {
        if (section == null) return;
        BlockPos origin = section.getRenderOrigin();
        // Beyond the loaded area, the same piece would come back under another position.
        if (origin.getX() != x || origin.getY() != y || origin.getZ() != z) return;
        SectionMesh mesh = section.getSectionMesh();
        for (ChunkSectionLayer layer : layers) {
            if (mesh.getBuffers(layer) != null) {
                waiting.add(section);
                return;
            }
        }
    }

    /** Draws the next portion. After the last one, the new map replaces the old one. */
    void paint(Minecraft minecraft, RenderPipeline pipeline) {
        if (hiddenView == null) return;
        int last = Math.min(waiting.size(), next + portion);
        // Other threads may replace the shape of a piece at any time, so each one is looked up only once.
        List<SectionMesh> meshes = waiting.subList(next, last).stream().map(RenderSection::getSectionMesh).toList();
        writeNumbers(hiddenView, last);
        GpuBuffer block = numbers.currentBuffer();

        // Most pieces share one list of corners. It has to be long enough before the drawing starts.
        RenderSystem.AutoStorageIndexBuffer corners = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int most = 6;
        for (SectionMesh mesh : meshes) most = Math.max(most, mostCorners(mesh));
        GpuBuffer sharedCorners = corners.getBuffer(most);
        VertexFormat.IndexType sharedType = corners.type();
        GpuTextureView atlas = minecraft.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();

        boolean first = next == 0;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Dynamic Nature " + name, hidden.getColorTextureView(), OptionalInt.empty(),
                hidden.getDepthTextureView(), first ? OptionalDouble.of(1.0) : OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            pass.bindTexture("BlockSampler", atlas, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.setUniform("NatureLight", block.slice(0, MATRIX));
            for (int i = 0; i < meshes.size(); i++) {
                draw(pass, meshes.get(i), block.slice((long) spacing * (i + 1), POSITION), sharedCorners, sharedType);
            }
        }
        numbers.rotate();
        next = last;
        if (next >= waiting.size()) finish();
    }

    private void draw(RenderPass pass, SectionMesh mesh, GpuBufferSlice position, GpuBuffer sharedCorners, VertexFormat.IndexType sharedType) {
        for (ChunkSectionLayer layer : layers) {
            SectionBuffers buffers = mesh.getBuffers(layer);
            if (buffers == null) continue;
            pass.setUniform("NatureSection", position);
            pass.setVertexBuffer(0, buffers.getVertexBuffer());
            if (buffers.getIndexBuffer() == null) {
                pass.setIndexBuffer(sharedCorners, sharedType);
            } else {
                pass.setIndexBuffer(buffers.getIndexBuffer(), buffers.getIndexType());
            }
            pass.drawIndexed(0, 0, buffers.getIndexCount(), 1);
        }
    }

    private int mostCorners(SectionMesh mesh) {
        int most = 0;
        for (ChunkSectionLayer layer : layers) {
            SectionBuffers buffers = mesh.getBuffers(layer);
            if (buffers != null && buffers.getIndexBuffer() == null) most = Math.max(most, buffers.getIndexCount());
        }
        return most;
    }

    /** The matrix of the light first, then the position of every piece of this portion. */
    private void writeNumbers(ShadowView view, int last) {
        try (GpuBuffer.MappedView memory = RenderSystem.getDevice().createCommandEncoder().mapBuffer(numbers.currentBuffer(), false, true)) {
            ByteBuffer data = memory.data();
            view.toClip().get(0, data);
            for (int i = next; i < last; i++) {
                BlockPos origin = waiting.get(i).getRenderOrigin();
                int start = spacing * (i - next + 1);
                data.putFloat(start, (float) (origin.getX() - view.middleX()));
                data.putFloat(start + 4, (float) (origin.getY() - view.middleY()));
                data.putFloat(start + 8, (float) (origin.getZ() - view.middleZ()));
                data.putFloat(start + 12, 0.0F);
            }
        }
    }

    private void finish() {
        TextureTarget finished = hidden;
        hidden = shown;
        shown = finished;
        shownView = hiddenView;
        hiddenView = null;
        waiting.clear();
        next = 0;
    }

    /** Forgets the map, for example because another world was entered. */
    void forget() {
        shownView = null;
        hiddenView = null;
        waiting.clear();
        next = 0;
    }

    @Override
    public void close() {
        forget();
        shown.destroyBuffers();
        hidden.destroyBuffers();
        numbers.close();
    }
}
