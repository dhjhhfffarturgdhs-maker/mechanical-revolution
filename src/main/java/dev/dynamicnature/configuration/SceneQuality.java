package dev.dynamicnature.configuration;

import java.util.Locale;

/**
 * How much work the built-in shaders may do for one picture.
 *
 * <p>All numbers are limits for the graphics card, except {@link #sectionsPerFrame()}: that one protects the processor.
 * Higher values look better and cost frame rate.</p>
 */
public enum SceneQuality {
    OFF(16, 16, 1, 2, 0, 0, 0, 0),
    LOW(1024, 56, 48, 3, 6, 6, 10, 0),
    MEDIUM(2048, 88, 96, 2, 10, 8, 18, 20),
    HIGH(3072, 120, 160, 2, 16, 12, 28, 32);

    private final int shadowPixels;
    private final int shadowRadius;
    private final int sectionsPerFrame;
    private final int airDivisor;
    private final int airSteps;
    private final int cornerSamples;
    private final int cloudSteps;
    private final int mirrorSteps;

    SceneQuality(int shadowPixels, int shadowRadius, int sectionsPerFrame, int airDivisor, int airSteps, int cornerSamples,
                 int cloudSteps, int mirrorSteps) {
        this.shadowPixels = shadowPixels;
        this.shadowRadius = shadowRadius;
        this.sectionsPerFrame = sectionsPerFrame;
        this.airDivisor = airDivisor;
        this.airSteps = airSteps;
        this.cornerSamples = cornerSamples;
        this.cloudSteps = cloudSteps;
        this.mirrorSteps = mirrorSteps;
    }

    public boolean isOn() {
        return this != OFF;
    }

    /** Width and height of the shadow map in pixels. */
    public int shadowPixels() {
        return shadowPixels;
    }

    /** How far around the player shadows reach, in blocks. */
    public int shadowRadius() {
        return shadowRadius;
    }

    /** Pieces of the world that are drawn into the shadow map per picture. The map is finished after several pictures. */
    public int sectionsPerFrame() {
        return sectionsPerFrame;
    }

    /** Mist and clouds are computed on a smaller picture: 2 means half the width and half the height. */
    public int airDivisor() {
        return airDivisor;
    }

    /** Points on the way of the light at which mist and light shafts are measured. */
    public int airSteps() {
        return airSteps;
    }

    /** Points around a pixel that decide whether it lies in a corner. */
    public int cornerSamples() {
        return cornerSamples;
    }

    /** Points inside the cloud layer at which its thickness is measured. */
    public int cloudSteps() {
        return cloudSteps;
    }

    /** Steps with which a mirrored ray searches the picture. 0 means that water mirrors only the sky. */
    public int mirrorSteps() {
        return mirrorSteps;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
