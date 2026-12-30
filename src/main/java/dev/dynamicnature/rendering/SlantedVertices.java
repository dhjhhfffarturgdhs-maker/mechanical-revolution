package dev.dynamicnature.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;

/**
 * Lets rain and snow lean with the wind, and takes a little of the strong blue out of the rain.
 *
 * <p>Minecraft draws falling rain as upright strips. This class stands between Minecraft and the graphics card and moves
 * every corner sideways, the more the higher it is. All positions are relative to the camera, so at the height of the
 * eyes nothing moves.</p>
 */
final class SlantedVertices implements VertexConsumer {
    private final VertexConsumer target;
    private final float slopeX;
    private final float slopeZ;
    private final int tint;

    /** @param tint multiplied with the colour of the picture */
    SlantedVertices(VertexConsumer target, float slopeX, float slopeZ, int tint) {
        this.target = target;
        this.slopeX = slopeX;
        this.slopeZ = slopeZ;
        this.tint = tint;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        target.addVertex(x - y * slopeX, y, z - y * slopeZ);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        return setColor(ARGB.color(alpha, red, green, blue));
    }

    @Override
    public VertexConsumer setColor(int color) {
        target.setColor(ARGB.multiply(color, tint));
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
