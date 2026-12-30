package dev.dynamicnature.shaders.scene;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The world as the light sees it: a box of blocks around the player, looked at along the rays of the light.
 *
 * <p>What the light can see is lit, everything behind it lies in the shadow. That is the whole trick of a shadow map:
 * draw the world once from here, remember only the distances, and compare every visible point with them later.</p>
 */
final class ShadowView {
    /** The box moves in steps. Otherwise the edges of the shadows would tremble while the player walks. */
    private static final double STEP = 8.0;
    private static final int SECTION = 16;

    private final double middleX;
    private final double middleY;
    private final double middleZ;
    private final Vector3f light;
    private final Vector3f right;
    private final Vector3f up;
    private final double radius;
    private final double reach;

    /**
     * @param x      position of the player
     * @param light  direction towards the light, length 1
     * @param radius half the width of the box in blocks
     * @param reach  how far the box extends towards the light and away from it
     */
    ShadowView(double x, double y, double z, Vector3f light, double radius, double reach) {
        this.middleX = Math.round(x / STEP) * STEP;
        this.middleY = Math.round(y / STEP) * STEP;
        this.middleZ = Math.round(z / STEP) * STEP;
        this.light = new Vector3f(light);
        this.right = new Vector3f(0.0F, 0.0F, 1.0F).cross(light).normalize();
        this.up = new Vector3f(light).cross(right);
        this.radius = radius;
        this.reach = reach;
    }

    /** From a position relative to the middle of the box to the picture of the light, all three axes from -1 to 1. */
    Matrix4f toClip() {
        float across = (float) (1.0 / radius);
        float along = (float) (-1.0 / reach);
        return new Matrix4f(
                right.x * across, up.x * across, light.x * along, 0.0F,
                right.y * across, up.y * across, light.y * along, 0.0F,
                right.z * across, up.z * across, light.z * along, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F);
    }

    /** From a position relative to the camera to the place in the finished map, all three axes from 0 to 1. */
    Matrix4f toMap(double cameraX, double cameraY, double cameraZ) {
        return new Matrix4f().translate(0.5F, 0.5F, 0.5F).scale(0.5F).mul(toClip())
                .translate((float) (cameraX - middleX), (float) (cameraY - middleY), (float) (cameraZ - middleZ));
    }

    /** Whether a section, a cube of 16 blocks, can be seen in this view. The arguments are its lowest corner. */
    boolean sees(int x, int y, int z) {
        float dx = (float) (x + SECTION / 2 - middleX);
        float dy = (float) (y + SECTION / 2 - middleY);
        float dz = (float) (z + SECTION / 2 - middleZ);
        return Math.abs(right.dot(dx, dy, dz)) < radius + halfWidth(right)
                && Math.abs(up.dot(dx, dy, dz)) < radius + halfWidth(up)
                && Math.abs(light.dot(dx, dy, dz)) < reach - halfWidth(light);
    }

    /** How far a section extends from its middle in one direction. */
    private static double halfWidth(Vector3f axis) {
        return SECTION / 2.0 * (Math.abs(axis.x) + Math.abs(axis.y) + Math.abs(axis.z));
    }

    /** Blocks between the middle of the box and the player. */
    double distanceTo(double x, double y, double z) {
        return Math.sqrt((x - middleX) * (x - middleX) + (y - middleY) * (y - middleY) + (z - middleZ) * (z - middleZ));
    }

    /** Sections farther away than this, measured along the ground, are never seen. */
    int sectionsAround() {
        return (int) Math.ceil((radius + reach) / SECTION);
    }

    double middleX() {
        return middleX;
    }

    double middleY() {
        return middleY;
    }

    double middleZ() {
        return middleZ;
    }

    double radius() {
        return radius;
    }
}
