package dev.dynamicnature.shaders.scene;

import java.nio.ByteBuffer;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

/**
 * All numbers that the shaders need for one picture.
 *
 * <p>A shader runs on the graphics card and cannot ask the game anything. So everything it has to know is packed into
 * one block of memory before each picture. The shaders read the same block in {@code shaders/include/frame.glsl}. The
 * order must be the same on both sides, and a test makes sure that it is.</p>
 */
final class SceneFrame {
    /** The lines of the block after the three matrices. Every line holds four numbers, called x, y, z and w. */
    enum Row {
        /** x, z: position, starting again from 0 every {@link SceneFrame#WRAP} blocks; y: height; w: view distance in blocks. */
        CAMERA_POSITION,
        /** xyz: towards the light that throws shadows; w: how clearly they are visible. */
        LIGHT_DIRECTION,
        /** rgb: colour of that light; w: 0 at night, 1 by day. */
        LIGHT_COLOR,
        /** xyz: towards the visible sun or moon; w: brightness of the glow around it. */
        SUN_DIRECTION,
        /** rgb: colour of the sky above; w: how much clouds and fog hide the sun. */
        SKY_COLOR,
        /** rgb: colour of the clouds; w: share of the sky they cover, 0 switches them off. */
        CLOUD_COLOR,
        /** x: height of the lower side; y: thickness; zw: how far the wind has carried them. */
        CLOUD_LAYER,
        /** x: rain, y: snow, z: fog, w: dust. */
        AIR,
        /** x: darkness, y: nearness of a storm cell, z: heat, w: nearness of a tornado. */
        STORM,
        /** x: spring, y: summer, z: autumn, w: winter. */
        SEASON,
        /** x: wetness of the ground, y: sparkle of fresh snow, z: rainbow, w: northern lights. */
        GROUND,
        /** x: density at the ground per block; y: height of the ground; z: how fast it thins out upwards; w: light shafts. */
        MIST,
        /** x: seconds, starting again every hour; yzw: free. */
        CLOCK,
        /** x: 0 air, 1 water, 2 lava, 3 powder snow around the eyes; y: under the open sky; z: not in a cave; w: 1 if there is a sky. */
        PLACE,
        /** x: size of a pixel in the shadow map; y: radius in blocks; z: size of a pixel in the roof map; w: 0 until both are ready. */
        SHADOWS,
        /** x: mirrors on water; y: glow; z: colours; w: drops and shimmering air. */
        EFFECTS
    }

    /** Positions start again after this many blocks. All patterns of the shaders repeat evenly in this distance. */
    static final double WRAP = 4096.0;
    static final int BYTES = 3 * 64 + Row.values().length * 16;

    final Matrix4f cameraToWorld = new Matrix4f();
    final Matrix4f sunMap = new Matrix4f();
    final Matrix4f skyMap = new Matrix4f();
    private final float[] rows = new float[Row.values().length * 4];

    void set(Row row, double x, double y, double z, double w) {
        int start = row.ordinal() * 4;
        rows[start] = (float) x;
        rows[start + 1] = (float) y;
        rows[start + 2] = (float) z;
        rows[start + 3] = (float) w;
    }

    void set(Row row, Vector3fc xyz, double w) {
        set(row, xyz.x(), xyz.y(), xyz.z(), w);
    }

    /** A colour in Minecraft's format {@code 0xRRGGBB} and one more number. */
    void setColor(Row row, int color, double w) {
        set(row, (color >> 16 & 0xFF) / 255.0, (color >> 8 & 0xFF) / 255.0, (color & 0xFF) / 255.0, w);
    }

    float get(Row row, int index) {
        return rows[row.ordinal() * 4 + index];
    }

    static double wrap(double position) {
        return position - Math.floor(position / WRAP) * WRAP;
    }

    /** Copies everything to the memory of the graphics card, starting at index 0. */
    void writeTo(ByteBuffer target) {
        cameraToWorld.get(0, target);
        sunMap.get(64, target);
        skyMap.get(128, target);
        for (int i = 0; i < rows.length; i++) target.putFloat(192 + i * 4, rows[i]);
    }
}
