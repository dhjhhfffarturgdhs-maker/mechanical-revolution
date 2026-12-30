package dev.dynamicnature.particles;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.dynamicnature.DynamicNature;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * Two ways of drawing for very thin particles.
 *
 * <p>Minecraft leaves out every point of a particle that is almost transparent. That is right for sparks and leaves, but
 * mist and clouds would get a hard edge and look like balls.</p>
 */
final class SoftLayers {
    /** Mist and dust have the light and the fog of the place where they are. */
    static final SingleQuadParticle.Layer MIST = layer("mist");
    /**
     * Minecraft's fog would give storm clouds the colour of the horizon, and against a dark sky they would look like soap
     * bubbles. So they keep their own colour and dissolve in the distance.
     */
    static final SingleQuadParticle.Layer STORM_CLOUD = layer("storm_cloud");

    private SoftLayers() {}

    private static SingleQuadParticle.Layer layer(String name) {
        return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES,
                RenderPipelines.register(RenderPipeline.builder(RenderPipelines.PARTICLE_SNIPPET)
                        .withLocation(DynamicNature.id("pipeline/" + name))
                        .withFragmentShader(DynamicNature.id("core/" + name))
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthWrite(false)
                        .build()));
    }
}
