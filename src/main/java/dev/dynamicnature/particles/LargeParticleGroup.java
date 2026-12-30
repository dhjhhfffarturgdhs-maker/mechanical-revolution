package dev.dynamicnature.particles;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.dynamicnature.DynamicNature;
import net.fabricmc.fabric.api.client.particle.v1.ParticleRendererRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.ParticleGroupRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.phys.AABB;

/**
 * Draws the storm clouds, which are many blocks wide.
 *
 * <p>Minecraft leaves out a particle as soon as its centre is outside the picture. Nobody notices that with a spark, but
 * a whole cloud would suddenly vanish at the edge of the screen. This group looks at the full size instead.</p>
 */
final class LargeParticleGroup extends QuadParticleGroup {
    static final ParticleRenderType TYPE = new ParticleRenderType("dynamicnature:large");
    /** No particle of this mod reaches further than this from its centre. */
    private static final double REACH = 45.0;
    /**
     * A way of drawing for clouds. Minecraft's fog would give them the colour of the horizon, and against a dark sky they
     * would look like soap bubbles. So they keep their own colour and dissolve in the distance.
     */
    static final SingleQuadParticle.Layer LAYER = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES,
            RenderPipelines.register(RenderPipeline.builder(RenderPipelines.PARTICLE_SNIPPET)
                    .withLocation(DynamicNature.id("pipeline/storm_cloud"))
                    .withFragmentShader(DynamicNature.id("core/storm_cloud"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .build()));

    private LargeParticleGroup(ParticleEngine engine) {
        super(engine, TYPE);
    }

    static void register() {
        ParticleRendererRegistry.register(TYPE, LargeParticleGroup::new);
    }

    @Override
    public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
        return super.extractRenderState(new WideFrustum(frustum), camera, partialTick);
    }

    /** The visible area, but a point also counts as visible if something large around it would be. */
    private static final class WideFrustum extends Frustum {
        private WideFrustum(Frustum original) {
            super(original);
        }

        @Override
        public boolean pointInFrustum(double x, double y, double z) {
            return isVisible(new AABB(x - REACH, y - REACH, z - REACH, x + REACH, y + REACH, z + REACH));
        }
    }
}
