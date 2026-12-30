package dev.dynamicnature.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Lets rain and snow lean with the wind.
 *
 * <p>Minecraft draws falling rain as upright strips. This class stands between Minecraft and the graphics card and moves
 * every corner sideways, the more the higher it is. All positions are relative to the camera, so at the height of the
 * eyes nothing moves.</p>
 */
final class SlantedVertices implements VertexConsumer {
    private final VertexConsumer target;
    private final float slopeX;
    private final float slopeZ;

    SlantedVertices(VertexConsumer target, float slopeX, float slopeZ) {
        this.target = target;
        this.slopeX = slopeX;
        this.slopeZ = slopeZ;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        target.addVertex(x - y * slopeX, y, z - y * slopeZ);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        target.setColor(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer setColor(int color) {
        target.setColor(color);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        target.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        target.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        target.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        target.setNormal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        target.setLineWidth(width);
        return this;
    }
}
